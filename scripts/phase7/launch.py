"""Bounded Windows MPJ launch. Does not claim remote daemon cleanup on timeout."""
import argparse, csv, os, pathlib, re, subprocess, sys, time, math, hashlib
ROOT=pathlib.Path(__file__).resolve().parents[2]
def sha(path):
    h=hashlib.sha256()
    with path.open('rb') as f:
        for part in iter(lambda:f.read(1<<20),b''): h.update(part)
    return h.hexdigest()
def main():
    p=argparse.ArgumentParser();p.add_argument('--dataset',required=True);p.add_argument('--output',required=True)
    p.add_argument('--ranks',type=int,default=4);p.add_argument('--chunk',type=int,default=1024);p.add_argument('--threshold',type=int,default=5)
    p.add_argument('--warmups',type=int,default=2);p.add_argument('--runs',type=int,default=5);p.add_argument('--weights',default='equal')
    p.add_argument('--device',choices=['multicore','niodev'],default='multicore');p.add_argument('--machines');p.add_argument('--timeout',type=int,default=300)
    p.add_argument('--max-task-bytes', type=int)
    p.add_argument('--startup-delay-ms',type=int,default=0)
    a=p.parse_args();os.chdir(ROOT)
    if not 0 <= a.startup_delay_ms <= 60000:
        p.error('Startup delay must be between 0 and 60000 ms')
    if a.startup_delay_ms and a.device != 'niodev':
        p.error('Startup delay is only for niodev')
    if os.name!='nt':p.error('This launcher targets Windows MPJ Express; use native mpjrun directly elsewhere.')
    if not 1<=a.ranks<=64 or not 1<=a.chunk<=4096 or a.threshold<1 or not 0<=a.warmups<=100 or not 1<=a.runs<=100 or a.timeout<1:p.error('Invalid numeric arguments')
    if a.weights.lower() not in ('equal', 'adaptive'):
        try: w=[float(x) for x in a.weights.split(',')]
        except ValueError:p.error('Invalid weights')
        if len(w)!=a.ranks or any(not math.isfinite(x) or x<=0 for x in w):p.error('Invalid weights')
    if a.device=='niodev' and not a.machines:p.error('niodev requires --machines')
    if a.device=='multicore' and a.machines:p.error('--machines is only for niodev')
    home=pathlib.Path(os.environ.get('MPJ_HOME',r'C:\mpj'));launcher=home/'bin'/'mpjrun.bat'
    dataset=pathlib.Path(a.dataset).resolve();out=pathlib.Path(a.output).resolve();classes=(ROOT/'java/target/mpi-classes').resolve()
    if not launcher.is_file() or not dataset.is_file() or not (classes/'com/dsla/mpi/MpiMain.class').is_file():p.error('Missing launcher, dataset or compiled MPI class')
    if out.exists():p.error('Output already exists; choose a fresh directory')
    out.parent.mkdir(parents=True,exist_ok=True);log=out.parent/(out.name+'.launcher.txt')
    if log.exists():p.error('Launcher log already exists; choose a fresh output directory')
    args=[str(launcher),'-np',str(a.ranks),'-dev',a.device,'-cp',str(classes)]
    if a.machines:
        machines=pathlib.Path(a.machines).resolve()
        if not machines.is_file():p.error('Missing machines file')
        args+=['-machinesfile',str(machines)]
    args+=['com.dsla.mpi.MpiMain',str(dataset),str(out),str(a.chunk),str(a.threshold),str(a.warmups),str(a.runs),a.weights]
    if a.max_task_bytes is not None:
        if not 49 <= a.max_task_bytes <= (16 * 1024 * 1024 + 11):
            p.error('Task byte cap is outside the frame bounds')
        args.append(str(a.max_task_bytes))
    if a.startup_delay_ms:
        args.append('--dsla-startup-delay-ms='+str(a.startup_delay_ms))
    # Avoid cmd metacharacter/expansion ambiguity in user-provided paths.
    for x in args:
        if any(c in x for c in '\"%!?^&|<>\r\n'):p.error('Unsafe character in command argument: '+x)
    env=os.environ.copy();env['MPJ_HOME']=str(home)
    cmd='"'+' '.join('"'+x+'"' if (' ' in x or i==0) else x for i,x in enumerate(args))+'"'
    before=sha(dataset);start=time.perf_counter()
    with log.open('w',encoding='utf-8') as stream:
        stream.write('device='+a.device+'\ncommand='+cmd+'\n');stream.flush()
        proc=subprocess.Popen('cmd.exe /d /s /c '+cmd,stdout=stream,stderr=subprocess.STDOUT,env=env)
        try: code=proc.wait(timeout=a.timeout)
        except (subprocess.TimeoutExpired,KeyboardInterrupt):
            subprocess.run(['taskkill','/PID',str(proc.pid),'/T','/F'],capture_output=True,check=False)
            raise SystemExit('MPJ interrupted/timed out. Local process tree termination attempted; check remote daemons manually. Log: '+str(log))
    print(log.read_text(encoding='utf-8',errors='replace'))
    if code or not (out/'validation.txt').is_file() or not (out/'validation.txt').read_text().startswith('PASS:') or f'DSLA_MPI_PASS ranks={a.ranks} runs={a.runs}' not in log.read_text(errors='replace'):
        raise SystemExit('MPJ run failed or did not publish a verified result. Log: '+str(log))
    with (out/'raw.csv').open(newline='') as f: rows=list(csv.DictReader(f))
    with (out/'ranks.csv').open(newline='') as f: rank_rows=list(csv.DictReader(f))
    with (out/'deployment.csv').open(newline='') as f: deployment=list(csv.DictReader(f))
    if len(rows)!=a.runs or len(rank_rows)!=a.ranks*a.runs or len(deployment)!=a.ranks or any(r['results_match']!='true' or int(r['ranks'])!=a.ranks for r in rows):raise SystemExit('Invalid output counts')
    if len({r['security_sha256'] for r in rows})!=1 or {int(r['rank']) for r in deployment}!=set(range(a.ranks)):raise SystemExit('Invalid security/deployment evidence')
    if before!=sha(dataset):raise SystemExit('Dataset changed during execution')
    hosts={r['hostname'].lower() for r in deployment}
    if a.device=='niodev' and (len(hosts)<2 or 'unknown' in hosts):raise SystemExit('niodev did not prove two distinct hostnames; do not report as two-computer LAN')
    with (out/'run-metadata.csv').open('w',newline='',encoding='utf-8') as f:
        w=csv.writer(f);w.writerow(['device','dataset_sha256','dataset','ranks','chunk','threshold','warmups','runs','weights','launcher_wall_seconds','hosts','startup_delay_ms']);w.writerow([a.device,before,str(dataset),a.ranks,a.chunk,a.threshold,a.warmups,a.runs,a.weights,time.perf_counter()-start,len(hosts),a.startup_delay_ms])
    print('MPI LAUNCH VERIFIED:',out)
if __name__=='__main__':main()
