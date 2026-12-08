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
template<class F> float timed(F f){Event a,b; CUDA(cudaEventRecord(a.e)); f(); CUDA(cudaEventRecord(b.e)); CUDA(cudaEventSynchronize(b.e)); float ms=0; CUDA(cudaEventElapsedTime(&ms,a.e,b.e)); return ms;}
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
 if(n){Device<Record> records(n); Device<unsigned> dc(3),di(in.ips),du(in.users);
 init=timed([&]{CUDA(cudaMemset(dc.p,0,3*sizeof(unsigned)));if(in.ips) CUDA(cudaMemset(di.p,0,in.ips*sizeof(unsigned)));if(in.users) CUDA(cudaMemset(du.p,0,in.users*sizeof(unsigned)));});
 h2d=timed([&]{CUDA(cudaMemcpy(records.p,in.rows.data(),n*sizeof(Record),cudaMemcpyHostToDevice));});
 kernel=timed([&]{analyze<<<grid,block,3*block*sizeof(unsigned)>>>(records.p,n,dc.p,di.p,du.p);CUDA(cudaGetLastError());});
 d2h=timed([&]{CUDA(cudaMemcpy(counts,dc.p,sizeof(counts),cudaMemcpyDeviceToHost));if(in.ips) CUDA(cudaMemcpy(ips.data(),di.p,in.ips*sizeof(unsigned),cudaMemcpyDeviceToHost));if(in.users) CUDA(cudaMemcpy(users.data(),du.p,in.users*sizeof(unsigned),cudaMemcpyDeviceToHost));});
 }
 double elapsed=std::chrono::duration<double,std::milli>(std::chrono::steady_clock::now()-start).count();
 std::cout<<std::fixed<<std::setprecision(6)<<"DSLA_CUDA_RESULT_V1\n"<<n<<' '<<counts[0]<<' '<<counts[1]<<' '<<counts[2]<<' '<<grid<<' '<<block<<'\n'<<h2d<<' '<<kernel<<' '<<d2h<<' '<<init<<' '<<elapsed<<'\n';
 for(auto v:ips) std::cout<<v<<' '; std::cout<<'\n'; for(auto v:users) std::cout<<v<<' '; std::cout<<"\nEND\n"; if(!std::cout) throw std::runtime_error("output failed"); return 0;
 }catch(const std::exception& e){std::cerr<<"CUDA ERROR: "<<e.what()<<'\n';return 1;}}
