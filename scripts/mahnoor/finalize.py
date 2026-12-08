"""Run on the merged DSLA checkout; outputs only locally observed evidence."""
import argparse, csv, datetime, json, os, pathlib, platform, re, shutil, socket, subprocess, sys, time, uuid
from contextlib import contextmanager
from evidence import *
from presentation import generate as generate_presentation
ROOT=Path(__file__).resolve().parents[2]
CP='java/target/classes'
JAVA=['java','-Xmx1024m','-cp',CP]
COMPARE=JAVA+['com.dsla.finalbench.ComparisonMain']

def command(args, log=None, timeout=300):
    args=[str(x) for x in args]
    p=subprocess.run(args,cwd=ROOT,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=timeout,encoding='utf-8',errors='replace')
    if log:
        log=Path(log);log.parent.mkdir(parents=True,exist_ok=True);log.write_text(p.stdout,encoding='utf-8')
    if p.returncode:raise RuntimeError(f'Command failed {args[0]}: {p.stdout[-3000:]}')
    return p.stdout

def reference(path,threshold=5):
    s=command(COMPARE+['reference',path,threshold]);m=re.search(r'DSLA_REFERENCE_SHA256=([a-f0-9]{64})',s)
    if not m:raise RuntimeError('Sequential reference marker missing')
    return m.group(1)

def port():
    with socket.socket() as sock:sock.bind(('127.0.0.1',0));return sock.getsockname()[1]

@contextmanager
def workers(count,d):
    d.mkdir(parents=True,exist_ok=True);items=[];procs=[];logs=[];ports=set()
    try:
        for i in range(count):
            p=port()
            while p in ports:p=port()
            ports.add(p);name=f'bench{i+1}';f=(d/f'{name}.txt').open('w',encoding='utf-8');logs.append(f)
            proc=subprocess.Popen(['java','-Xmx384m','-cp',CP,'com.dsla.distributed.cli.WorkerMain','127.0.0.1',str(p),name,'2','8','4','15000','30000','5000'],cwd=ROOT,stdout=f,stderr=subprocess.STDOUT);procs.append(proc)
            deadline=time.monotonic()+15
            while True:
                if proc.poll() is not None:raise RuntimeError(f'Worker {name} exited; see {d}')
                try:
                    with socket.create_connection(('127.0.0.1',p),timeout=0.5):pass
                    break
                except OSError:
                    if time.monotonic()>deadline:raise RuntimeError(f'Worker {name} not ready')
                    time.sleep(.2)
            items.append(f'{name}\t127.0.0.1\t{p}\t1')
        config=d/'workers.tsv';config.write_text('\n'.join(items)+'\n',encoding='utf-8');yield config
    finally:
        for p in procs:
            if p.poll() is None:p.terminate()
        for p in procs:
            try:p.wait(timeout=10)
            except subprocess.TimeoutExpired:p.kill();p.wait(timeout=5)
        for f in logs:f.close()

def dataset(size):
    p=ROOT/f'datasets/generated/mpi-{size}-seed42.csv'
    if not p.is_file():command(JAVA+['com.dsla.app.Main','generate',p,size,42])
    if not p.is_file():raise RuntimeError(f'Dataset generation failed {p}')
    return p

def evidence_data(root):
    paths=list((ROOT/'datasets').rglob('*.csv'))
    # Arqam's same-host benchmark archives exact inputs alongside the measured evidence.
    paths.extend((ROOT/'results/phase-10/arqam').glob('matched-*/n*/input.csv'))
    return {sha(p):p for p in paths if p.is_file()}

def environment(out):
    d=out/'environment';d.mkdir();info={'recorded_utc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'hostname':socket.gethostname(),'platform':platform.platform(),'logical_processors':os.cpu_count(),'git':command(['git','rev-parse','HEAD']).strip(),'java':command(['java','-version']).strip(),'python':sys.version}
    if os.name=='nt':
        ps="Get-CimInstance Win32_Processor | Select-Object Name,NumberOfCores,NumberOfLogicalProcessors | ConvertTo-Json -Compress; Get-CimInstance Win32_ComputerSystem | Select-Object TotalPhysicalMemory | ConvertTo-Json -Compress; Get-CimInstance Win32_VideoController | Select-Object Name | ConvertTo-Json -Compress"
        info['hardware']=command(['powershell','-NoProfile','-Command',ps]).strip()
    (d/'environment.json').write_text(json.dumps(info,indent=2),encoding='utf-8');return info

def graph(summary,cuda_metrics,out):
    import matplotlib
    matplotlib.use('Agg')
    import matplotlib.pyplot as plt
    g=out/'graphs';g.mkdir();groups=collections.defaultdict(list)
    for r in summary:
        if r['comparison_status']=='MATCHED':groups[(r['environment'],r['dataset_sha256'],r['records'],r['timing_scope'])].append(r)
    for i,((env,h,n,scope),rr) in enumerate(groups.items(),1):
        rr=sorted(rr,key=lambda r:(r['engine'],int(r['units'])))
        labels=[r['engine']+'\n'+r['units']+' '+r['unit_kind'] for r in rr]
        for metric,label in [('median_ms','Median milliseconds'),('speedup','Speedup vs matched sequential'),('records_per_second','Records/second')]:
            fig,ax=plt.subplots(figsize=(max(9,len(rr)*1.15),5));ax.bar(labels,[float(r[metric]) for r in rr]);ax.set_ylabel(label);ax.set_title(f'{n} records | {env} | {scope}');ax.tick_params(axis='x',labelsize=8);fig.tight_layout();fig.savefig(g/f'{i:02d}-{metric}.png',dpi=150);plt.close(fig)
    bymetric=collections.defaultdict(list)
    for row in cuda_metrics:bymetric[(row['source'],row['metric'])].append(row)
    for i,((source,metric),rr) in enumerate(bymetric.items(),1):
        if len(rr)>200:continue
        fig,ax=plt.subplots(figsize=(10,4.5));ax.plot([r['source_row'] for r in rr],[r['value'] for r in rr],marker='.');ax.set_xlabel('Original CUDA median.csv row index (configuration, not time)');ax.set_ylabel(metric);ax.set_title('Arqam CUDA: '+metric+'\n'+Path(source).parent.name);fig.tight_layout();fig.savefig(g/f'cuda-{i:02d}.png',dpi=150);plt.close(fig)
    return len(list(g.glob('*.png')))

def report(out,info,summary,issues,cuda_files,graphs,smoke,local_count,mpi_count):
    docs=out/'documentation';docs.mkdir();engines=sorted({r['engine'] for r in summary});matched=sorted({r['engine'] for r in summary if r['comparison_status']=='MATCHED'});scope='\n'.join('- '+x for x in issues) or '- No normalization errors reported.'
    lines=['# DSLA final comparative results — Mahnoor Fatima','',f"Recorded: {info['recorded_utc']}",f"Host: {info['hostname']}",f"Source revision: {info['git']}",'',f'Fresh local comparison configurations: {local_count}. Verified imported MPI configurations: {mpi_count}. CUDA source CSVs inventoried: {len(cuda_files)}. Graphs: {graphs}.',f'Normalized engines: {", ".join(engines) or "none"}. Matched baseline engines: {", ".join(matched) or "none"}.',f'Unified MPI/adapter smoke: {smoke}.','', '## Measured performance','', '|Engine|Records|Units|Environment|Scope|Median ms|Speedup|Efficiency|','|---|---:|---:|---|---|---:|---:|---:|']
    for r in summary:
        fmt=lambda x: f'{float(x):.4f}' if x!='' else '—'
        lines.append(f"|{r['engine']}|{r['records']}|{r['units']} {r['unit_kind']}|{r['environment']}|{r['timing_scope']}|{fmt(r['median_ms'])}|{fmt(r['speedup'])}|{fmt(r['efficiency'])}|")
    lines+=['','## Interpretation','', 'Speedup = matched sequential median / engine median. Efficiency = speedup / nominal thread, worker or rank count; these unit types are not interchangeable. Throughput = records / elapsed seconds. Amdahl’s Law gives an ideal bound 1/(s+(1-s)/p); network, synchronization and memory overhead can make real speedup smaller. No serial fraction is inferred without a suitable model.','', 'Local timing starts after parsing and ends after global aggregation, excludes startup and validation; MPI historical multicore measurements use the same broad boundary but a separate JVM/session. The comparison is exploratory, not a synchronized CPU/GPU trial. Socket/MPI non-compute residual includes coordination, serialization, waiting and aggregation; it is not pure wire time. CUDA kernel or transfer metrics retain original names/units and are not mixed with parsed-to-global times. Missing timings are blank, not zero.','', '## Evidence and limitations','',scope,'','- [Environment](../environment/environment.json)','- [Normalized raw measurements](../comparison/normalized-raw.csv)','- [Normalized medians](../comparison/summary.csv)','- [Historical source summaries](../comparison/historical-source-summaries.csv)','- [CUDA original-source inventory](../cuda/cuda-inventory.csv)','- [CUDA original median metrics](../cuda/cuda-source-metrics.csv)','- [CUDA raw-to-median audit](../cuda/cuda-median-audit.csv)','- [CUDA original validation documents](../cuda/cuda-validation-inventory.csv)','']
    for p in sorted((out/'graphs').glob('*.png')):lines.append(f'![{p.stem}](../graphs/{p.name})')
    (docs/'results.md').write_text('\n'.join(lines)+'\n',encoding='utf-8')
    statuses=[('Phase 7 MPI ranks and collectives','Previously implemented; imported multicore evidence verified where available'),('Phase 7 genuine two-computer MPI','NOT VERIFIED'),('Phase 8 CUDA native execution','Arqam responsibility; '+('source artifacts inventoried' if cuda_files else 'no CUDA source CSVs found')+'; not executed on Mahnoor PC'),('Phase 8 GPU-independent CUDA import','CSV source inventory and schema validation implemented'),('Phase 9 MPI Java process integration',smoke),('Phase 9 shared CLI CUDA dispatch','Arqam implementation; no replacement by this package'),('Phase 10 seven-engine same-scope comparison','PARTIAL OR CROSS-HOST: '+', '.join(matched)),('Phase 10 cross-engine complete security fingerprint','For normalized rows checked against sequential reference; legacy CUDA not independently verified'),('Phase 11 documentation and graphs',f'{graphs} plots generated from actual evidence'),('Phase 12 post-merge validation','Requires tests on merged main'),('Phase 12 1001 genuine commits','Requires final main history count'),('Phase 6 manual faults and remote report','Previously omitted; no new evidence claimed')]
    (docs/'traceability.md').write_text('# Requirement traceability\n\n|Requirement|Observed status|\n|---|---|\n'+'\n'.join(f'|{a}|{b}|' for a,b in statuses)+'\n',encoding='utf-8')
    (docs/'individual-contribution.md').write_text('# Mahnoor Fatima — individual contribution\n\nBS Cyber Security | Distributed Security Log Analyzer\n\n- MPI rank allocation, serialization and global security aggregation (Phase 7).\n- GPU-independent evidence import and comparison validation (Phase 8).\n- Optional Java MPI process facade and evidence validation (Phase 9).\n- Matched-boundary Java/MPI comparison, report processing and graphs (Phase 10).\n- Results, limitations and traceability (Phases 11–12).\n\n'+f'Actual normalized engines: {", ".join(engines)}. Fresh local configurations: {local_count}. Imported MPI configurations: {mpi_count}. CUDA source CSVs: {len(cuda_files)}.\n\nThe GPU implementation and measurements belong to Arqam. This report does not claim unperformed experiments.\n\nSee [results](results.md) and [traceability](traceability.md).\n',encoding='utf-8')

def main():
    p=argparse.ArgumentParser();p.add_argument('--sizes',type=int,nargs='+',default=[1000,10000,100000]);p.add_argument('--threads',type=int,default=4);p.add_argument('--workers',type=int,default=2);p.add_argument('--warmups',type=int,default=2);p.add_argument('--runs',type=int,default=5);p.add_argument('--reuse-only',action='store_true');p.add_argument('--skip-mpi-smoke',action='store_true');a=p.parse_args()
    if not 1<=a.threads<=8 or not 1<=a.workers<=4 or not 0<=a.warmups<=20 or not 1<=a.runs<=20 or any(n<a.threads or n<a.workers or n>1000000 for n in a.sizes):p.error('Invalid benchmark bounds')
    os.chdir(ROOT);out=ROOT/'results/phase-12/mahnoor'/('run-'+datetime.datetime.now().strftime('%Y%m%d-%H%M%S')+'-'+uuid.uuid4().hex[:6]);out.mkdir(parents=True);print('Output:',out,flush=True)
    info=environment(out);env='mahnoor-'+re.sub(r'[^A-Za-z0-9_.-]','_',info['hostname'].lower());issues=[];all_rows=[];local_count=mpi_count=0;smoke='NOT RUN';comparison=out/'comparison';comparison.mkdir()
    if not a.reuse_only:
        with workers(a.workers,out/'local'/'deployment') as config:
            for n in a.sizes:
                path=dataset(n);d=out/'local'/f'n{n}-t{a.threads}-w{a.workers}'
                text=command(COMPARE+[path,d,a.threads,config,1024,5,a.warmups,a.runs,env],out/'local'/f'n{n}-console.txt',600)
                if 'DSLA_COMPARISON_PASS' not in text:raise RuntimeError('Missing Java validation marker')
                marker(d/'validation.txt');rows=normalize(read(d/'raw.csv'));group_summary(rows);all_rows.extend(rows);local_count+=1;print('Verified five local engines:',n,flush=True)
    else:issues.append('Fresh local five-engine benchmark omitted; historic Phase 6 evidence remains separate and is not assigned retroactive dataset hashes.')
    # MPI equal configurations only in common table; original weighted evidence remains in Phase 7.
    paths=evidence_data(ROOT);cache={};mpi_sources=[]
    for matrix in ('benchmark','benchmark-r8'):
        base=ROOT/'results/phase-07'/matrix
        for m in sorted(base.rglob('run-metadata.csv')) if base.exists() else []:
            try:
                meta,=read(m);h=meta['dataset_sha256'];threshold=int(meta['threshold']);key=(h,threshold)
                if meta['weights']!='equal':continue
                if h not in paths:raise ValueError('Exact original dataset unavailable')
                dep=read(m.parent/'deployment.csv');host={r['hostname'].lower() for r in dep}
                if host!={info['hostname'].lower()}:raise ValueError('Original MPI hostname differs from current host')
                if key not in cache:cache[key]=reference(paths[h],threshold)
                rows,_=mpi_rows(m.parent,env,cache[key]);all_rows.extend(rows);mpi_count+=1;mpi_sources.append(dict(source=str(m.relative_to(ROOT)).replace('\\','/'),sha256=sha(m),dataset_sha256=h,configuration=m.parent.name))
            except (OSError,ValueError,KeyError,RuntimeError) as e:issues.append(f'MPI {m.parent.name}: {e}')
    write(comparison/'mpi-sources.csv',mpi_sources,['source','sha256','dataset_sha256','configuration']);print('Imported equal MPI configurations:',mpi_count,flush=True)
    if not mpi_count:issues.append('No matching historical MPI measurements imported.')
    if not a.skip_mpi_smoke:
        try:
            # Actual optional Java facade smoke, then existing shared application dispatch.
            sample=ROOT/'datasets/sample/auth_sample.csv';d=out/'mpi-adapter'
            s=command(JAVA+['com.dsla.finalbench.MpiProcessAdapter',sample,d/'facade',4,5,1,2,180],d/'facade-console.txt',200)
            if 'DSLA_MPI_ADAPTER_PASS' not in s:raise RuntimeError('MPI facade marker missing')
            s=command(JAVA+['com.dsla.app.Main','mpi','--dataset',sample,'--output',d/'unified','--ranks',4,'--warmups',1,'--runs',2,'--device','multicore'],d/'unified-console.txt',200)
            if 'MPI LAUNCH VERIFIED' not in s:raise RuntimeError('Unified MPI marker missing')
            rows,_=mpi_rows(d/'unified',env,reference(sample,5));smoke='PASS: Java facade and unified Main MPI command, four multicore ranks'
        except (OSError,ValueError,RuntimeError,subprocess.TimeoutExpired,KeyError) as e:smoke='NOT VERIFIED';issues.append('MPI integration smoke: '+str(e))
    else:issues.append('New MPI adapter/CLI smoke omitted by request.')
    history,_=historical_inventory(ROOT,comparison);issues.append(f'Historical Phase 6/7 evidence: {len(history)} source files inventoried separately. See historical-inventory.csv and historical-source-summaries.csv.');files,metrics,strict=cuda_inventory(ROOT,out/'cuda');audits=audit_cuda_pairs(ROOT,out/'cuda');cuda_docs=cuda_validation_inventory(ROOT,out/'cuda');print('CUDA source CSVs inventoried:',len(files),flush=True)
    if not files:issues.append('No Arqam CUDA source CSV files found. Synchronize his merged branch.')
    if cuda_docs:issues.append(f'{len(cuda_docs)} original CUDA validation documents inventoried; review source evidence for exact outcomes.')
    if audits:issues.append(f'CUDA raw-to-median audit: {sum(x["status"]=="MATCH" for x in audits)} matching metrics of {len(audits)} audit rows. See cuda-median-audit.csv; this does not establish full security equivalence.')
    if not strict:issues.append('CUDA legacy raw/median files are retained with source hashes/columns. No verified matching full-fingerprint exchange format was found; CUDA is excluded from the normalized seven-engine table.')
    # Only admit full-digest contract rows with exact input and an independently recomputed reference.
    groups=collections.defaultdict(list)
    for r in strict:groups[(r['dataset_sha256'],r['threshold'],r['security_sha256'])].append(r)
    for (h,t,digest),rows in groups.items():
        try:
            if h not in paths:raise ValueError('Missing exact CUDA dataset')
            if (h,int(t)) not in cache:cache[(h,int(t))]=reference(paths[h],int(t))
            if cache[(h,int(t))]!=digest:raise ValueError('CUDA reference fingerprint mismatch')
            # Arqam's environment remains distinct from Mahnoor's.
            if any(r['environment']==env for r in rows):raise ValueError('CUDA environment must identify actual GPU host, not Mahnoor PC')
            group_summary(rows);all_rows.extend(rows)
        except (ValueError,RuntimeError,KeyError,OSError) as e:issues.append('CUDA contract rejected: '+str(e))
    # Validate global consistency for all normalized rows before publishing.
    bydataset=collections.defaultdict(set)
    for r in all_rows:bydataset[(r['dataset_sha256'],r['threshold'])].add(r['security_sha256'])
    if any(len(v)!=1 for v in bydataset.values()):raise ValueError('Cross-engine fingerprint mismatch')
    summary=group_summary(all_rows) if all_rows else []
    write(comparison/'normalized-raw.csv',all_rows,FIELDS)
    summary_fields=['engine','records','dataset_sha256','threshold','environment','timing_scope','warmups','runs','units','unit_kind','median_ms','records_per_second','median_non_compute_residual_ns','median_payload_bytes','security_sha256','speedup','efficiency','comparison_status']
    write(comparison/'summary.csv',summary,summary_fields)
    issues.extend(['Genuine two-host niodev MPI remains unverified.','Phase 6 manual fault experiments and remote hardware evidence were omitted.','GPU and CPU cross-host comparisons are descriptive only; speedup requires the same environment and timing scope.','MPI weighted configurations remain in Phase 7 summaries; the common table imports equal allocation only.'])
    g=graph(summary,metrics,out);report(out,info,summary,issues,files,g,smoke,local_count,mpi_count)
    generate_presentation(ROOT/'docs/mahnoor-presentation-template.pptx',out/'documentation/mahnoor-final-presentation.pptx',dict(LOCAL=f'{local_count} fresh configurations; five engines per completed configuration.',MPI=f'{mpi_count} equal-allocation configurations revalidated; actual multicore evidence.',CUDA=f'{len(files)} source CSVs inventoried; GPU execution belongs to Arqam.',ENGINES=', '.join(sorted({r['engine'] for r in summary})) or 'None normalized',GRAPHS=f'{g} graphs generated from observed evidence.',SMOKE=smoke,REV='Source revision: '+info['git'][:12]))
    (out/'RUN-COMPLETE.txt').write_text('Evidence processing completed. See documentation/traceability.md for outstanding requirements.\n',encoding='utf-8')
    print('RESULTS:',out.relative_to(ROOT));print('Normalized engines:',', '.join(sorted({r['engine'] for r in summary})));print('Generated graphs:',g);print('See documentation/traceability.md for limitations.');print('DSLA_MAHNOOR_FINALIZE_COMPLETE')
if __name__=='__main__':main()
