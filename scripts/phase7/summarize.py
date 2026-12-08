"""Summarize only complete, locally validated MPI runs; never synthesize measurements."""
import csv, pathlib, statistics, sys, math
root=pathlib.Path(sys.argv[1]); summaries=[]
for meta in sorted(root.rglob('run-metadata.csv')):
    d=meta.parent
    def read(name):
        with (d/name).open(newline='',encoding='utf-8-sig') as f:return list(csv.DictReader(f))
    m,=read('run-metadata.csv');raw=read('raw.csv');ranks=read('ranks.csv')
    n=int(m['runs']);p=int(m['ranks']);assert n>0 and p>0
    if len(raw)!=n or len(ranks)!=n*p or not (d/'validation.txt').read_text().startswith('PASS:'):raise ValueError('Incomplete evidence '+str(d))
    if any(r['results_match']!='true' or int(r['ranks'])!=p for r in raw):raise ValueError('Invalid raw evidence '+str(d))
    if len({r['security_sha256'] for r in raw})!=1 or len({r['records'] for r in raw})!=1:raise ValueError('Inconsistent results '+str(d))
    if {int(r['run']) for r in raw}!=set(range(1,n+1)) or {(int(r['run']),int(r['rank'])) for r in ranks}!={(i,j) for i in range(1,n+1) for j in range(p)}:raise ValueError('Invalid run/rank coverage '+str(d))
    def med(field):return statistics.median(int(r[field]) for r in raw)
    elapsed=med('mpi_ns');base=med('baseline_ns');records=int(raw[0]['records']);assert elapsed>0 and base>0
    speed=base/elapsed
    summaries.append(dict(configuration=d.name,device=m['device'],dataset_sha256=m['dataset_sha256'],ranks=p,records=records,weights=m['weights'],warmups=m['warmups'],runs=n,median_mpi_ms=elapsed/1e6,median_baseline_ms=base/1e6,speedup=speed,rank_efficiency=speed/p,records_per_second=records*1e9/elapsed,median_non_compute_residual_ms=med('non_compute_residual_ns')/1e6,median_payload_bytes=med('payload_bytes'),security_sha256=raw[0]['security_sha256'],results_match='true'))
if not summaries:raise SystemExit('No verified MPI configurations found')
with (root/'summary.csv').open('w',newline='',encoding='utf-8') as f:
    w=csv.DictWriter(f,fieldnames=list(summaries[0]));w.writeheader();w.writerows(summaries)
print('Verified MPI configurations:',len(summaries))
