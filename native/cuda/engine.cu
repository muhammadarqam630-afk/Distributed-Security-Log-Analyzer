#include "protocol.hpp"
#include <cuda_runtime.h>
#include <iostream>
#include <iomanip>
#include <chrono>
#include <algorithm>
#include <optional>
using dsla::Record;

struct GpuRecord {
    int status;
    int ip;
    int user;
};
static_assert(sizeof(GpuRecord) == 12);

static GpuRecord encodeForDevice(const Record& record) {
    return {record.valid ? record.status : 0, record.ip, record.user};
}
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

__device__ unsigned warpSum(unsigned value) {
    for (int offset = warpSize / 2; offset > 0; offset /= 2) {
        value += __shfl_down_sync(0xffffffffu, value, offset);
    }
    return value;
}

__device__ void addFailureCount(unsigned* counts, int key, unsigned activeLanes) {
    const unsigned peers = __match_any_sync(activeLanes, key);
    const int lane = threadIdx.x % warpSize;
    if (lane == __ffs(peers) - 1) {
        atomicAdd(counts + key, static_cast<unsigned>(__popc(peers)));
    }
}

__global__ void analyze(const GpuRecord* rows, int n, unsigned* counts,
                        unsigned* ips, unsigned* users) {
    // The largest supported block contains 32 warps.
    __shared__ unsigned totals[3][32];
    unsigned success = 0, failure = 0, invalid = 0;
    const int stride = blockDim.x * gridDim.x;
    for (int k = blockIdx.x * blockDim.x + threadIdx.x; k < n; k += stride) {
        const GpuRecord row = rows[k];
        if (row.status == 0) {
            ++invalid;
        } else if (row.status == 1) {
            ++success;
        } else {
            ++failure;
            const unsigned failedLanes = __activemask();
            addFailureCount(ips, row.ip, failedLanes);
            addFailureCount(users, row.user, failedLanes);
        }
    }

    const unsigned lane = threadIdx.x % warpSize;
    const unsigned warp = threadIdx.x / warpSize;
    success = warpSum(success);
    failure = warpSum(failure);
    invalid = warpSum(invalid);
    if (lane == 0) {
        totals[0][warp] = success;
        totals[1][warp] = failure;
        totals[2][warp] = invalid;
    }
    __syncthreads();

    if (warp == 0) {
        const bool active = lane < blockDim.x / warpSize;
        success = warpSum(active ? totals[0][lane] : 0);
        failure = warpSum(active ? totals[1][lane] : 0);
        invalid = warpSum(active ? totals[2][lane] : 0);
        if (lane == 0) {
            if (success) atomicAdd(counts, success);
            if (failure) atomicAdd(counts + 1, failure);
            if (invalid) atomicAdd(counts + 2, invalid);
        }
    }
}

constexpr int chunkCapacity = 262144;

static int automaticGrid(int records, int block, const cudaDeviceProp& properties) {
    constexpr int waves = 2;
    int activeBlocksPerMultiprocessor = 0;
    CUDA(cudaOccupancyMaxActiveBlocksPerMultiprocessor(
        &activeBlocksPerMultiprocessor, analyze, block, 0));
    const int availableWork = (std::min(records, chunkCapacity) + block - 1) / block;
    const int residentBlocks = activeBlocksPerMultiprocessor * properties.multiProcessorCount;
    return std::max(1, std::min({availableWork, waves * residentBlocks, 65535,
                                 properties.maxGridSize[0]}));
}

int main(int argc,char** argv){try{
 auto start=std::chrono::steady_clock::now();
 if (argc < 4 || argc > 5) {
     throw std::runtime_error("usage: dsla_cuda INPUT BLOCK GRID (0=automatic) [STREAMS (1 or 2)]");
 }
 int block=dsla::number(argv[2],32,1024), grid=dsla::number(argv[3],0,65535); if(block&(block-1)) throw std::runtime_error("block must be a power of two");
 const int streams = argc == 5 ? dsla::number(argv[4], 1, 2) : 2;
 auto in=dsla::read_input(argv[1]); int n=static_cast<int>(in.rows.size());
 CUDA(cudaSetDevice(0)); cudaDeviceProp prop{}; CUDA(cudaGetDeviceProperties(&prop,0));
 if(block>prop.maxThreadsPerBlock) throw std::runtime_error("block exceeds device limit");
 if (!grid) grid = automaticGrid(n, block, prop);
 if (grid > prop.maxGridSize[0]) throw std::runtime_error("grid exceeds device limit");
 std::vector<unsigned> ips(in.ips),users(in.users); unsigned counts[3]={}; float h2d=0,kernel=0,d2h=0,init=0;
 if (n) {
     const int capacity = std::min(n, chunkCapacity);
     const int lanes = n > capacity ? streams : 1;
     Device<GpuRecord> records(capacity), nextRecords(lanes == 2 ? capacity : 0);
     Device<unsigned> dc(3), di(in.ips), du(in.users);
     PinnedBuffer<GpuRecord> staging(capacity), nextStaging(lanes == 2 ? capacity : 0);
     PinnedBuffer<unsigned> hostCounts(3), hostIps(in.ips), hostUsers(in.users);
     Stream stream;
     std::optional<Stream> nextStream;
     if (lanes == 2) nextStream.emplace();
     StageTiming initialization, download;
     initialization.record(stream.handle, [&] {
         CUDA(cudaMemsetAsync(dc.p, 0, sizeof(counts), stream.handle));
         if (in.ips) CUDA(cudaMemsetAsync(di.p, 0, in.ips * sizeof(unsigned), stream.handle));
         if (in.users) CUDA(cudaMemsetAsync(du.p, 0, in.users * sizeof(unsigned), stream.handle));
     });
     if (lanes == 2) {
         CUDA(cudaStreamWaitEvent(nextStream->handle, initialization.end.e, 0));
     }
     const int chunks = (n + capacity - 1) / capacity;
     std::vector<StageTiming> uploads(chunks), analyses(chunks);
     for (int chunk = 0; chunk < chunks; ++chunk) {
         const int offset = chunk * capacity;
         const int count = std::min(capacity, n - offset);
         const int chunkGrid = chunks == 1 ? grid : std::min(grid, (count + block - 1) / block);
         const bool secondLane = chunk % lanes != 0;
         const cudaStream_t lane = secondLane ? nextStream->handle : stream.handle;
         GpuRecord* const buffer = secondLane ? nextRecords.p : records.p;
         GpuRecord* const hostBuffer = secondLane ? nextStaging.data : staging.data;
         // The previous upload on this lane must finish before the CPU overwrites its input.
         if (chunk >= lanes) CUDA(cudaEventSynchronize(uploads[chunk - lanes].end.e));
         const auto first = in.rows.begin() + offset;
         std::transform(first, first + count, hostBuffer, encodeForDevice);
         uploads[chunk].record(lane, [&] {
             CUDA(cudaMemcpyAsync(buffer, hostBuffer, count * sizeof(GpuRecord),
                                  cudaMemcpyHostToDevice, lane));
         });
         analyses[chunk].record(lane, [&] {
             analyze<<<chunkGrid, block, 0, lane>>>(
                 buffer, count, dc.p, di.p, du.p);
             CUDA(cudaGetLastError());
         });
     }
     if (lanes == 2) {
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
