#pragma once
#include <vector>
#include <string>
#include <fstream>
#include <stdexcept>
#include <cstdint>
#include <limits>
namespace dsla {
constexpr int MAX_RECORDS=2000000;
// Normalize validity during parsing so this layout can be uploaded directly.
struct Record { int status, ip, user; };
static_assert(sizeof(Record)==12);
struct Input { int ips, users; std::vector<Record> rows; };
inline Input read_input(const char* path) {
 std::ifstream f(path); std::string magic; long long n,i,u;
 if (!(f>>magic>>n>>i>>u)||magic!="DSLA_CUDA_V1"||n<0||n>MAX_RECORDS||i<0||i>n||u<0||u>n) throw std::runtime_error("invalid input header");
 Input in{static_cast<int>(i),static_cast<int>(u),{}}; in.rows.reserve(static_cast<size_t>(n));
 for(long long k=0;k<n;k++) { Record r{}; int valid; if(!(f>>valid>>r.status>>r.ip>>r.user)||valid<0||valid>1||r.status<0||r.status>2) throw std::runtime_error("invalid record encoding");
  if(valid && r.status==2) {if(r.ip<0||r.ip>=i||r.user<0||r.user>=u) throw std::runtime_error("invalid failure identifier");}
  else if(r.ip!=-1||r.user!=-1) throw std::runtime_error("unexpected identifier");
  if (!valid) r.status = 0;
  in.rows.push_back(r);
 } std::string extra; if(f>>extra) throw std::runtime_error("trailing input"); return in;
}
inline int number(const char* s,int lo,int hi) {size_t end=0; std::string t(s); long long v=std::stoll(t,&end); if(end!=t.size()||v<lo||v>hi) throw std::runtime_error("invalid numeric argument"); return static_cast<int>(v);}
}
