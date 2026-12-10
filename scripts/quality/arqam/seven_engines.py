"""Run only on a host with working CUDA and MPJ. All seven engines use the same input.
No GPU fallback. Refuse partial or incompatible evidence as a completed seven-engine run.
"""
import argparse,datetime,json,os,platform,socket,subprocess,sys,uuid
from pathlib import Path
ROOT=Path(__file__).resolve().parents[3];os.chdir(ROOT)
sys.path.insert(0,str(ROOT/'scripts/mahnoor'))
from finalize import workers,command,reference
from evidence import normalize,read,write,group_summary,mpi_rows,marker,sha,FIELDS
JAVA=['java','-Xmx1024m','-cp','java/target/classes']
EXPECTED={'SEQUENTIAL','MULTITHREADED','PRODUCER_CONSUMER','FORK_JOIN','DISTRIBUTED','MPI','CUDA'}
def main():
    p=argparse.ArgumentParser();p.add_argument('--exe',default='native/cuda/build/dsla_cuda.exe',type=Path);p.add_argument('--sizes',nargs='+',type=int,default=[1000,10000,100000]);p.add_argument('--runs',type=int,default=5);p.add_argument('--warmups',type=int,default=2);p.add_argument('--threads',type=int,default=4);p.add_argument('--ranks',type=int,default=4);p.add_argument('--workers',type=int,default=2);a=p.parse_args()
    if not a.exe.is_file() or not Path('java/target/mpi-classes/com/dsla/mpi/MpiMain.class').is_file():p.error('Build CUDA and optional MPJ classes first')
    if len(set(a.sizes))!=len(a.sizes) or min(a.sizes)<max(a.threads,a.workers,1) or max(a.sizes)>1000000 or not 1<=a.runs<=100 or not 0<=a.warmups<=100 or not 1<=a.threads<=16 or not 1<=a.ranks<=16 or not 1<=a.workers<=8:p.error('Invalid bounded experiment settings')
    identifier=datetime.datetime.now(datetime.timezone.utc).strftime('%Y%m%dT%H%M%S')+'-'+uuid.uuid4().hex[:8];out=ROOT/'results/phase-10/arqam'/('matched-'+identifier);out.mkdir(parents=True)
    env='gpu-host-'+identifier;info=dict(environment=env,hostname=socket.gethostname(),platform=platform.platform(),logical_processors=os.cpu_count(),revision=command(['git','rev-parse','HEAD']).strip(),java=command(['java','-version']).strip(),exe_sha256=sha(a.exe),settings={k:str(v) for k,v in vars(a).items()})
    if os.name=='nt':
        try:
            info['hardware']=command(['powershell','-NoProfile','-Command','Get-CimInstance Win32_Processor | Select-Object Name,NumberOfCores,NumberOfLogicalProcessors | ConvertTo-Json -Compress; Get-CimInstance Win32_ComputerSystem | Select-Object TotalPhysicalMemory | ConvertTo-Json -Compress']).strip()
        except (OSError, RuntimeError) as failure:
            info['hardware_inventory_warning']=str(failure)
            info['processor']=platform.processor()
    else:
        info['processor']=platform.processor()
    try:info['gpu']=command(['nvidia-smi','--query-gpu=name,driver_version,memory.total','--format=csv,noheader']).strip()
    except (OSError,RuntimeError) as e:info['gpu_inventory_warning']=str(e)
    (out/'environment.json').write_text(json.dumps(info,indent=2),encoding='utf-8')
    rows=[]
    for size in a.sizes:
        folder=out/f'n{size}';folder.mkdir()
        # Preserve the exact input in the evidence directory so it can be independently validated.
        dataset=folder/'input.csv';command(JAVA+['com.dsla.app.Main','generate',dataset,size,42],folder/'generate.txt')
        with workers(a.workers,folder/'deployment') as cfg:
            command(JAVA+['com.dsla.finalbench.ComparisonMain',dataset,folder/'local',a.threads,cfg,1024,5,a.warmups,a.runs,env],folder/'local-console.txt',600)
        marker(folder/'local/validation.txt');local=normalize(read(folder/'local/raw.csv'))
        command(JAVA+['com.dsla.cuda.CudaComparableBenchmark',dataset,folder/'cuda',a.exe.resolve(),256,5,a.warmups,a.runs,env],folder/'cuda-console.txt',1800)
        marker(folder/'cuda/validation.txt');gpu=normalize(read(folder/'cuda/raw.csv'),'CUDA')
        command([sys.executable,'scripts/phase7/launch.py','--dataset',dataset,'--output',folder/'mpi','--ranks',a.ranks,'--warmups',a.warmups,'--runs',a.runs,'--device','multicore'],folder/'mpi-console.txt',600)
        if {r['hostname'].lower() for r in read(folder/'mpi/deployment.csv')}!={socket.gethostname().lower()}:raise ValueError('MPI ranks did not execute on local host')
        expected=reference(dataset,5);mpi,meta=mpi_rows(folder/'mpi',env,expected)
        combined=local+gpu+mpi
        if {r['engine'] for r in combined}!=EXPECTED or any(r['dataset_sha256']!=sha(dataset) or r['security_sha256']!=expected or int(r['records'])!=size for r in combined):raise ValueError('Seven-engine identity mismatch')
        summary=group_summary(combined)
        if len(summary)!=7 or any(r['comparison_status']!='MATCHED' for r in summary):raise ValueError('Unmatched timing boundaries')
        rows.extend(combined);print('Verified all seven engines:',size,flush=True)
    write(out/'seven-engine-raw.csv',rows,FIELDS);write(out/'seven-engine-summary.csv',group_summary(rows));(out/'PASS.txt').write_text('PASS: all seven engines, exact datasets, complete security fingerprints, same host and scope. Engines executed in separate blocks; no simultaneous trial or two-host MPI claim.\n',encoding='utf-8')
    print('SEVEN_ENGINE_QUALITY_PASS',out)
if __name__=='__main__':main()
