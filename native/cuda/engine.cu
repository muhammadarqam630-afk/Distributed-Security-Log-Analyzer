#include "protocol.hpp"
#include <cuda_runtime.h>
#include <iostream>
#include <iomanip>
#include <chrono>
#include <algorithm>
#include <climits>
using dsla::Record;
static void check(cudaError_t e,const char* op){if(e!=cudaSuccess) throw std::runtime_error(std::string(op)+": "+cudaGetErrorString(e));}
#define CUDA(x) check((x),#x)
template<class T> struct Device {T* p=nullptr; explicit Device(size_t n){if(n) CUDA(cudaMalloc(reinterpret_cast<void**>(&p),n*sizeof(T)));} ~Device(){if(p) cudaFree(p);} Device(const Device&)=delete; Device& operator=(const Device&)=delete;};
struct Event {cudaEvent_t e{}; Event(){CUDA(cudaEventCreate(&e));} ~Event(){cudaEventDestroy(e);} Event(const Event&)=delete; Event& operator=(const Event&)=delete;};
template<class T>
struct PinnedBuffer {
    T* data = nullptr;

    explicit PinnedBuffer(size_t count) {
        if (count) CUDA(cudaMallocHost(reinterpret_cast<void**>(&data), count * sizeof(T)));
    }

    ~PinnedBuffer() {
        if (data) cudaFreeHost(data);
    }

    PinnedBuffer(const PinnedBuffer&) = delete;
    PinnedBuffer& operator=(const PinnedBuffer&) = delete;
};

struct Stream {
    cudaStream_t handle{};
    Stream() { CUDA(cudaStreamCreateWithFlags(&handle, cudaStreamNonBlocking)); }
    ~Stream() {
        // Drain queued work before buffers are released during error unwinding.
        cudaStreamSynchronize(handle);
        cudaStreamDestroy(handle);
    }
    Stream(const Stream&) = delete;
    Stream& operator=(const Stream&) = delete;
};

struct StageTiming {
    Event begin, end;

    template<class Operation>
    void record(cudaStream_t stream, Operation operation) {
        CUDA(cudaEventRecord(begin.e, stream));
        operation();
        CUDA(cudaEventRecord(end.e, stream));
    }

    float milliseconds() const {
        float duration = 0;
        CUDA(cudaEventElapsedTime(&duration, begin.e, end.e));
        return duration;
    }
};

__global__ void analyze(const Record* rows,int n,unsigned* counts,unsigned* ips,unsigned* users){
 extern __shared__ unsigned shared[];
 unsigned s=0,f=0,v=0; unsigned t=threadIdx.x; int stride=blockDim.x*gridDim.x;
 for(int k=blockIdx.x*blockDim.x+t;k<n;k+=stride){Record r=rows[k]; if(!r.valid||r.status==0) ++v; else if(r.status==1) ++s; else {++f; atomicAdd(ips+r.ip,1u); atomicAdd(users+r.user,1u);}}
 shared[t]=s; shared[blockDim.x+t]=f; shared[2*blockDim.x+t]=v; __syncthreads();
 for(unsigned offset=blockDim.x/2;offset;offset/=2){if(t<offset){shared[t]+=shared[t+offset];shared[blockDim.x+t]+=shared[blockDim.x+t+offset];shared[2*blockDim.x+t]+=shared[2*blockDim.x+t+offset];} __syncthreads();}
 if(t==0){atomicAdd(counts,shared[0]);atomicAdd(counts+1,shared[blockDim.x]);atomicAdd(counts+2,shared[2*blockDim.x]);}
}
int main(int argc,char** argv){try{
 auto start=std::chrono::steady_clock::now();
 if(argc!=4) throw std::runtime_error("usage: dsla_cuda INPUT BLOCK GRID (0=automatic)");
 int block=dsla::number(argv[2],32,1024), grid=dsla::number(argv[3],0,65535); if(block&(block-1)) throw std::runtime_error("block must be a power of two");
 auto in=dsla::read_input(argv[1]); int n=static_cast<int>(in.rows.size());
 CUDA(cudaSetDevice(0)); cudaDeviceProp prop{}; CUDA(cudaGetDeviceProperties(&prop,0));
 if(block>prop.maxThreadsPerBlock||3ull*block*sizeof(unsigned)>prop.sharedMemPerBlock) throw std::runtime_error("block exceeds device limit");
 if(!grid) grid=std::min(65535,std::max(1,(n+block-1)/block)); if(grid>prop.maxGridSize[0]) throw std::runtime_error("grid exceeds device limit");
 std::vector<unsigned> ips(in.ips),users(in.users); unsigned counts[3]={}; float h2d=0,kernel=0,d2h=0,init=0;
 if (n) {
     constexpr int chunkCapacity = 262144;
     const int capacity = std::min(n, chunkCapacity);
     Device<Record> records(capacity), nextRecords(n > capacity ? capacity : 0);
     Device<unsigned> dc(3), di(in.ips), du(in.users);
     PinnedBuffer<Record> staging(capacity), nextStaging(n > capacity ? capacity : 0);
     PinnedBuffer<unsigned> hostCounts(3), hostIps(in.ips), hostUsers(in.users);
     Stream stream, nextStream;
     StageTiming initialization, download;
     initialization.record(stream.handle, [&] {
         CUDA(cudaMemsetAsync(dc.p, 0, sizeof(counts), stream.handle));
         if (in.ips) CUDA(cudaMemsetAsync(di.p, 0, in.ips * sizeof(unsigned), stream.handle));
         if (in.users) CUDA(cudaMemsetAsync(du.p, 0, in.users * sizeof(unsigned), stream.handle));
     });
     if (n > capacity) {
         CUDA(cudaStreamWaitEvent(nextStream.handle, initialization.end.e, 0));
     }
     const int chunks = (n + capacity - 1) / capacity;
     std::vector<StageTiming> uploads(chunks), analyses(chunks);
     for (int chunk = 0; chunk < chunks; ++chunk) {
         const int offset = chunk * capacity;
         const int count = std::min(capacity, n - offset);
         const int chunkGrid = chunks == 1 ? grid : std::min(grid, (count + block - 1) / block);
         const bool secondLane = chunk % 2 != 0;
         const cudaStream_t lane = secondLane ? nextStream.handle : stream.handle;
         Record* const buffer = secondLane ? nextRecords.p : records.p;
         Record* const hostBuffer = secondLane ? nextStaging.data : staging.data;
         // The previous upload on this lane must finish before the CPU overwrites its input.
         if (chunk >= 2) CUDA(cudaEventSynchronize(uploads[chunk - 2].end.e));
         std::copy_n(in.rows.data() + offset, count, hostBuffer);
         uploads[chunk].record(lane, [&] {
             CUDA(cudaMemcpyAsync(buffer, hostBuffer, count * sizeof(Record),
                                  cudaMemcpyHostToDevice, lane));
         });
         analyses[chunk].record(lane, [&] {
             analyze<<<chunkGrid, block, 3 * block * sizeof(unsigned), lane>>>(
                 buffer, count, dc.p, di.p, du.p);
             CUDA(cudaGetLastError());
         });
     }
     if (chunks > 1) {
         const int lastSecondLaneChunk = chunks % 2 == 0 ? chunks - 1 : chunks - 2;
         CUDA(cudaStreamWaitEvent(stream.handle, analyses[lastSecondLaneChunk].end.e, 0));
     }
     download.record(stream.handle, [&] {
         CUDA(cudaMemcpyAsync(hostCounts.data, dc.p, sizeof(counts), cudaMemcpyDeviceToHost, stream.handle));
         if (in.ips) CUDA(cudaMemcpyAsync(hostIps.data, di.p, in.ips * sizeof(unsigned),
                                        cudaMemcpyDeviceToHost, stream.handle));
         if (in.users) CUDA(cudaMemcpyAsync(hostUsers.data, du.p, in.users * sizeof(unsigned),
                                          cudaMemcpyDeviceToHost, stream.handle));
     });
     CUDA(cudaStreamSynchronize(stream.handle));
     std::copy_n(hostCounts.data, 3, counts);
     if (in.ips) std::copy_n(hostIps.data, in.ips, ips.begin());
     if (in.users) std::copy_n(hostUsers.data, in.users, users.begin());
     init = initialization.milliseconds();
     for (int chunk = 0; chunk < chunks; ++chunk) {
         h2d += uploads[chunk].milliseconds();
         kernel += analyses[chunk].milliseconds();
     }
     d2h = download.milliseconds();
 }
 double elapsed=std::chrono::duration<double,std::milli>(std::chrono::steady_clock::now()-start).count();
 std::cout<<std::fixed<<std::setprecision(6)<<"DSLA_CUDA_RESULT_V1\n"<<n<<' '<<counts[0]<<' '<<counts[1]<<' '<<counts[2]<<' '<<grid<<' '<<block<<'\n'<<h2d<<' '<<kernel<<' '<<d2h<<' '<<init<<' '<<elapsed<<'\n';
 for(auto v:ips) std::cout<<v<<' '; std::cout<<'\n'; for(auto v:users) std::cout<<v<<' '; std::cout<<"\nEND\n"; if(!std::cout) throw std::runtime_error("output failed"); return 0;
 }catch(const std::exception& e){std::cerr<<"CUDA ERROR: "<<e.what()<<'\n';return 1;}}
