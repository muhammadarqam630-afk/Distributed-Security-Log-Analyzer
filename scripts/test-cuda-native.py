"""Independent host oracle; requires actual compiled CUDA executable."""
import argparse, csv, random, subprocess, tempfile, pathlib, math

def run(exe, path, block, grid, streams=None):
    command = [str(exe), str(path), str(block), str(grid)]
    if streams is not None:
        command.append(str(streams))
    return subprocess.run(command,capture_output=True,text=True,timeout=120)

def check(exe,path,rows,ni,nu,block,grid,streams=None):
    path.write_text('DSLA_CUDA_V1 %d %d %d\n'%(len(rows),ni,nu)+''.join('%d %d %d %d\n'%r for r in rows),encoding='ascii')
    p=run(exe,path,block,grid,streams)
    if p.returncode: raise RuntimeError(p.stderr)
    lines=p.stdout.splitlines(); assert len(lines)==6 and lines[0]=='DSLA_CUDA_RESULT_V1' and lines[5]=='END'
    counts=[0,0,0]; ips=[0]*ni; users=[0]*nu
    for v,s,i,u in rows:
        if not v or not s: counts[2]+=1
        elif s==1: counts[0]+=1
        else: counts[1]+=1; ips[i]+=1; users[u]+=1
    actual=list(map(int,lines[1].split())); assert actual[:4]==[len(rows),*counts] and actual[5]==block and (grid==0 or actual[4]==grid)
    assert list(map(int,lines[3].split()))==ips and list(map(int,lines[4].split()))==users
    ms=list(map(float,lines[2].split())); assert len(ms)==5 and all(math.isfinite(x) and x>=0 for x in ms)
    return [len(rows),block,actual[4],*counts,*ms]

def main():
    a=argparse.ArgumentParser(); a.add_argument('--exe',default='native/cuda/build/dsla_cuda.exe'); a.add_argument('--output',required=True); a.add_argument('--pipeline-boundaries',action='store_true'); args=a.parse_args(); exe=pathlib.Path(args.exe).resolve(); out=pathlib.Path(args.output); out.parent.mkdir(parents=True,exist_ok=True)
    if out.exists(): raise FileExistsError(out)
    rng=random.Random(703); results=[]
    with tempfile.TemporaryDirectory() as d:
        p=pathlib.Path(d)/'input.txt'
        for n in (0,1,31,257,10003,100000,1000000):
            ni=min(n,37); nu=min(n,23); rows=[]
            for k in range(n):
                v=rng.randrange(2) if k%7==0 else 1; s=rng.randrange(3); rows.append((v,s,k%ni,k%nu) if v and s==2 else (v,s,-1,-1))
            for b,g in ((32,1),(128,7),(256,0),(512,20),(1024,3)):
                results.append(check(exe,p,rows,ni,nu,b,g)); print(f'PASS records={n} block={b} grid={g}',flush=True)
        if args.pipeline_boundaries:
            chunk = 262144
            for n in (chunk - 1, chunk, chunk + 1, 2 * chunk, 2 * chunk + 1):
                rows = [(1, 2, k % 7, k % 5) for k in range(n)]
                results.append(check(exe, p, rows, 7, 5, 256, 0))
                print(f'PASS pipeline boundary records={n}', flush=True)
            results.append(check(exe, p, rows, 7, 5, 256, 0, streams=1))
            print(f'PASS single-stream reference records={len(rows)}', flush=True)
            n = chunk + 1
            rows = [(1, 2, k, n - 1 - k) if k % 3 else (1, 1, -1, -1) for k in range(n)]
            results.append(check(exe, p, rows, n, n, 256, 0))
            print(f'PASS sparse high-cardinality histograms records={n}', flush=True)
        for invalid in ('BAD 0 0 0\n','DSLA_CUDA_V1 1 1 1\n1 2 2 0\n','DSLA_CUDA_V1 1 0 0\n','DSLA_CUDA_V1 0 0 0\nextra','DSLA_CUDA_V1 2000001 0 0\n'):
            p.write_text(invalid,encoding='ascii'); assert run(exe,p,256,0).returncode!=0
        p.write_text('DSLA_CUDA_V1 0 0 0\n',encoding='ascii'); assert run(exe,p,33,0).returncode!=0
        rejected = 6
        if args.pipeline_boundaries:
            for block, grid, streams in ((256, 0, 0), (256, 0, 3), (256, 0, "2x"),
                                         (256, -1, 2), (256, 65536, 2)):
                process = run(exe, p, block, grid, streams)
                assert process.returncode != 0 and not process.stdout
                assert process.stderr.startswith("CUDA ERROR:")
                rejected += 1
    with out.open('x',newline='',encoding='utf-8') as f:
        w=csv.writer(f);w.writerow(['records','block','grid','success','failed','invalid','h2d_ms','kernel_ms','d2h_ms','init_ms','native_ms']);w.writerows(results)
    print(f'NATIVE CUDA VALIDATION PASS: {len(results)} successful cases, {rejected} rejection cases')
if __name__=='__main__': main()
