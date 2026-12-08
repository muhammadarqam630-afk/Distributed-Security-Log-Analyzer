"""Evidence normalization; no synthetic measurements in repository output."""
import csv, hashlib, math, pathlib, statistics, collections, re, subprocess
from pathlib import Path
HEX=re.compile(r'[0-9a-f]{64}\Z')
ENGINES={'SEQUENTIAL','MULTITHREADED','PRODUCER_CONSUMER','FORK_JOIN','DISTRIBUTED','MPI','CUDA'}
FIELDS='engine run records dataset_sha256 threshold environment timing_scope warmups runs units unit_kind elapsed_ns non_compute_residual_ns payload_bytes security_sha256 results_match'.split()

def read(path):
    with Path(path).open(encoding='utf-8-sig',newline='') as f:
        reader=csv.DictReader(f)
        if not reader.fieldnames or len(set(reader.fieldnames))!=len(reader.fieldnames):raise ValueError(f'Invalid header: {path}')
        rows=list(reader)
        if any(None in row or any(v is None for v in row.values()) for row in rows):raise ValueError(f'Invalid CSV width: {path}')
        return rows

def write(path, rows, fields=None):
    path=Path(path);path.parent.mkdir(parents=True,exist_ok=True)
    if fields is None:
        if not rows:raise ValueError(f'No rows: {path}')
        fields=list(rows[0])
    with path.open('w',encoding='utf-8',newline='') as f:
        w=csv.DictWriter(f,fieldnames=fields);w.writeheader();w.writerows(rows)

def sha(path):
    h=hashlib.sha256()
    with Path(path).open('rb') as f:
        for b in iter(lambda:f.read(1<<20),b''):h.update(b)
    return h.hexdigest()

def positive(s):
    n=float(s)
    if not math.isfinite(n) or n<=0:raise ValueError(f'Nonpositive/nonfinite timing {s}')
    return n

def nonnegative(s):
    n=float(s)
    if not math.isfinite(n) or n<0:raise ValueError(f'Negative/nonfinite metric {s}')
    return n

def marker(path):
    if not Path(path).read_text(encoding='utf-8-sig').startswith('PASS:'):raise ValueError(f'Missing validation marker {path}')

def normalize(rows, expected_engine=None):
    if not rows:raise ValueError('No measurements')
    for r in rows:
        if not set(FIELDS)<=r.keys():raise ValueError('Missing measurement columns: '+str(set(FIELDS)-r.keys()))
        if r['engine'] not in ENGINES or expected_engine and r['engine']!=expected_engine or r['results_match'].lower()!='true':raise ValueError('Unverified or invalid engine')
        if not HEX.fullmatch(r['dataset_sha256']) or not HEX.fullmatch(r['security_sha256']):raise ValueError('Invalid fingerprint')
        if not r['environment'] or r['timing_scope'] not in ('parsed_to_global','end_to_end','kernel_only','native_pipeline'):raise ValueError('Invalid environment or timing scope')
        if int(r['threshold'])<1 or int(r['records'])<0 or int(r['runs'])<1 or int(r['warmups'])<0 or int(r['units'])<1 or int(r['run'])<1 or not r['unit_kind']:raise ValueError('Invalid run settings')
        positive(r['elapsed_ns'])
        for key in ('non_compute_residual_ns','payload_bytes'):
            if r[key]!='':nonnegative(r[key])
    normalized=[]
    for r in rows:
        row={k:r[k] for k in FIELDS}
        for name in ('run','records','threshold','warmups','runs','units'):
            row[name]=str(int(row[name]))
        if row['unit_kind'] not in ('thread','worker','rank','gpu'):
            raise ValueError('Unsupported processing unit')
        normalized.append(row)
    return normalized

def group_summary(rows):
    rows=normalize(rows); groups=collections.defaultdict(list)
    keys=['engine','records','dataset_sha256','threshold','environment','timing_scope','warmups','runs','units','unit_kind']
    for r in rows:groups[tuple(r[k] for k in keys)].append(r)
    summary=[]
    for k,rr in groups.items():
        d=dict(zip(keys,k));n=int(d['runs']);runs=[int(x['run']) for x in rr]
        if len(runs)!=n or set(runs)!=set(range(1,n+1)):raise ValueError('Missing/duplicate run: '+str(d))
        if len({x['security_sha256'] for x in rr})!=1:raise ValueError('Security fingerprint mismatch within configuration')
        median=statistics.median(positive(x['elapsed_ns']) for x in rr)
        def optional(field):
            vals=[nonnegative(x[field]) for x in rr if x[field]!='']
            if vals and len(vals)!=n:raise ValueError('Partially missing metric')
            return statistics.median(vals) if vals else ''
        summary.append({**d,'median_ms':median/1e6,'records_per_second':int(d['records'])*1e9/median,'median_non_compute_residual_ns':optional('non_compute_residual_ns'),'median_payload_bytes':optional('payload_bytes'),'security_sha256':rr[0]['security_sha256'],'speedup':'','efficiency':'','comparison_status':'NO MATCHED BASELINE'})
    baselines={}
    match=['dataset_sha256','records','threshold','environment','timing_scope','warmups','runs','security_sha256']
    for row in summary:
        if row['engine']=='SEQUENTIAL':
            key=tuple(row[x] for x in match)
            if key in baselines:raise ValueError('Ambiguous sequential baseline')
            baselines[key]=row['median_ms']
    for row in summary:
        base=baselines.get(tuple(row[x] for x in match))
        if base is not None:
            row['speedup']=base/row['median_ms'];row['efficiency']=row['speedup']/int(row['units']) if row['unit_kind'] in ('thread','worker','rank') else '';row['comparison_status']='MATCHED'
    return summary

def mpi_rows(d, environment, reference):
    d=Path(d);marker(d/'validation.txt'); meta,=read(d/'run-metadata.csv');raw=read(d/'raw.csv');ranks=read(d/'ranks.csv');deployment=read(d/'deployment.csv')
    p,n=int(meta['ranks']),int(meta['runs']); valid=int(meta['threshold']);warmups=int(meta['warmups'])
    if p<1 or n<1 or warmups<0 or valid<1 or len(raw)!=n or len(ranks)!=n*p or len(deployment)!=p:raise ValueError(f'Bad MPI coverage: {d}')
    if {int(r['rank']) for r in deployment}!=set(range(p)) or {(int(r['run']),int(r['rank'])) for r in ranks}!={(i,j) for i in range(1,n+1) for j in range(p)}:raise ValueError(f'Bad rank coverage {d}')
    hosts={r['hostname'].lower() for r in deployment}
    if meta['device']!='multicore' or len(hosts)!=1 or 'unknown' in hosts or int(meta['hosts'])!=len(hosts):raise ValueError('Only same-host multicore data can enter this comparison')
    if {int(r['run']) for r in raw}!=set(range(1,n+1)) or any(int(r['ranks'])!=p for r in raw):raise ValueError('Invalid MPI raw coverage')
    if len({r['records'] for r in raw})!=1:raise ValueError('Inconsistent MPI record count')
    for r in raw:
        rank_rows=[x for x in ranks if int(x['run'])==int(r['run'])]
        counts=[int(x['records']) for x in rank_rows]
        if any(v<0 for v in counts) or sum(counts)!=int(r['records']):raise ValueError('MPI record coverage mismatch (comparison uses clean input)')
        # Legacy fixtures may omit optional detail. Actual Phase 7 exports all these fields.
        detail=('tasks','compute_ns','payload_bytes','p2p_call_ns')
        if any(k in x for x in rank_rows for k in detail):
            if any(k not in x or int(x[k])<0 for x in rank_rows for k in detail):raise ValueError('Invalid MPI rank telemetry')
            maximum=max(int(x['compute_ns']) for x in rank_rows)
            if int(r['max_rank_compute_ns'])!=maximum or int(r['payload_bytes'])!=sum(int(x['payload_bytes']) for x in rank_rows) or int(r['non_compute_residual_ns'])!=max(0,int(r['mpi_ns'])-maximum):raise ValueError('MPI aggregate telemetry mismatch')
            if any((int(x['records'])==0)!=(int(x['tasks'])==0) for x in rank_rows):raise ValueError('MPI empty-rank task mismatch')
        if r['security_sha256']!=reference:raise ValueError('MPI digest differs from independently computed sequential reference')
    normalized=[dict(engine='MPI',run=r['run'],records=r['records'],dataset_sha256=meta['dataset_sha256'],threshold=meta['threshold'],environment=environment,timing_scope='parsed_to_global',warmups=meta['warmups'],runs=meta['runs'],units=meta['ranks'],unit_kind='rank',elapsed_ns=r['mpi_ns'],non_compute_residual_ns=r['non_compute_residual_ns'],payload_bytes=r['payload_bytes'],security_sha256=r['security_sha256'],results_match=r['results_match']) for r in raw]
    return normalize(normalized,'MPI'),meta

def cuda_inventory(repo, out):
    """Discover actual Arqam output, never guess GPU timing or hashes absent in source."""
    repo=Path(repo);out=Path(out);files=[];metrics=[];strict=[]
    for root in [repo/'results/phase-08/arqam',repo/'results/phase-09/arqam',repo/'results/phase-10/arqam']:
        for p in sorted(root.rglob('*.csv')) if root.exists() else []:
            try:
                rows=read(p); columns=list(rows[0]) if rows else []
                status='ARCHIVED SOURCE; NOT NORMALIZED'
                # The strict exchange format is optional and is checked separately.
                if p.name=='raw.csv' and rows and set(FIELDS)<=rows[0].keys():
                    if all(r['engine']=='CUDA' for r in rows):
                        candidate=normalize(rows,'CUDA');group_summary(candidate);strict.extend(candidate);status='SCHEMA VALID; CROSS-ENGINE CHECK PENDING'
                    else:
                        status='NON-CUDA COMPARISON SOURCE; NOT IMPORTED AS GPU DATA'
                files.append(dict(source=str(p.relative_to(repo)).replace('\\','/'),sha256=sha(p),rows=len(rows),columns=';'.join(columns),status=status))
                # Preserve original column names/units and original config row, not inferred semantics.
                if p.name=='median.csv':
                    for i,row in enumerate(rows,1):
                        for col,val in row.items():
                            if re.search(r'(^|_)(ns|us|ms|seconds|bytes|mbps|gbps|speedup|throughput)(_|$)',col.lower()):
                                try: metric=nonnegative(val)
                                except (ValueError,TypeError):continue
                                metrics.append(dict(source=str(p.relative_to(repo)).replace('\\','/'),source_row=i,metric=col,value=metric,configuration='; '.join(f'{k}={v}' for k,v in row.items() if k!=col)))
            except (ValueError,OSError) as e:files.append(dict(source=str(p.relative_to(repo)),sha256=sha(p),rows='',columns='',status='REJECTED: '+str(e)))
    write(out/'cuda-inventory.csv',files,['source','sha256','rows','columns','status']);write(out/'cuda-source-metrics.csv',metrics,['source','source_row','metric','value','configuration'])
    if strict:write(out/'cuda-contract-rows.csv',strict,FIELDS)
    return files,metrics,strict

def audit_cuda_pairs(repo,out):
    """Compare published CUDA medians to raw samples where headers establish a unique mapping."""
    repo,out=Path(repo),Path(out);audits=[]
    root=repo/'results/phase-10/arqam'
    for median in sorted(root.rglob('median.csv')) if root.exists() else []:
        raw=median.with_name('raw.csv');src=str(median.relative_to(repo)).replace('\\','/')
        if not raw.is_file():
            audits.append(dict(source=src,source_row='',metric='',samples='',reported='',recomputed='',status='RAW MISSING'));continue
        try:
            mr,rr=read(median),read(raw)
            if not mr or not rr:raise ValueError('Empty raw or median file')
            from cuda_audit import supports, audit
            if supports(rr,mr):
                audits.extend(dict(source=src,**r) for r in audit(rr,mr))
                continue
            columns=set(rr[0]);metrics={}
            for col in mr[0]:
                if not re.search(r'(^|_)(ns|us|ms|seconds|bytes|mbps|gbps|speedup|throughput)(_|$)',col.lower()):continue
                candidates=[c for c in dict.fromkeys([col,col.removeprefix('median_'),col.removesuffix('_median')]) if c in columns]
                if len(candidates)==1:metrics[col]=candidates[0]
            keys=[k for k in mr[0] if k in columns and k not in metrics and k not in {'run','trial','iteration','repeat','repetition','runs','warmups','samples','count','results_match','security_sha256'} and not re.search(r'(^|_)(ns|us|ms|seconds|bytes|mbps|gbps|speedup|throughput|median|mean|stddev|stdev|variance)(_|$)',k.lower())]
            if not keys or not metrics:raise ValueError('No unambiguous common configuration and timing columns')
            for i,m in enumerate(mr,1):
                selected=[r for r in rr if all(r[k]==m[k] for k in keys)]
                if not selected:
                    audits.append(dict(source=src,source_row=i,metric='',samples=0,reported='',recomputed='',status='NO RAW CONFIG MATCH'));continue
                for col,rawcol in metrics.items():
                    try:
                        actual=statistics.median(nonnegative(r[rawcol]) for r in selected);reported=nonnegative(m[col]);match=math.isclose(reported,actual,rel_tol=1e-5,abs_tol=.00051)
                        audits.append(dict(source=src,source_row=i,metric=col,samples=len(selected),reported=reported,recomputed=actual,status='MATCH' if match else 'DIFF: CHECK SOURCE ROUNDING/GROUPING'))
                    except (ValueError,TypeError) as e:audits.append(dict(source=src,source_row=i,metric=col,samples=len(selected),reported=m[col],recomputed='',status='UNVERIFIABLE: '+str(e)))
        except (ValueError,KeyError,OSError) as e:audits.append(dict(source=src,source_row='',metric='',samples='',reported='',recomputed='',status='UNVERIFIABLE: '+str(e)))
    write(out/'cuda-median-audit.csv',audits,['source','source_row','metric','samples','reported','recomputed','status']);return audits

def historical_inventory(repo,out):
    """Preserve verified prior matrices separately from newly fingerprinted comparisons."""
    repo,out=Path(repo),Path(out);inventory=[];metrics=[]
    for rel,kind in [('results/phase-06/combined-summary.csv','SOCKET_PHASE6'),('results/phase-06/combined-raw.csv','SOCKET_PHASE6'),('results/phase-07/benchmark/summary.csv','MPI_PHASE7'),('results/phase-07/benchmark-r8/summary.csv','MPI_PHASE7'),('results/phase-07/combined-summary.csv','MPI_PHASE7')]:
        p=repo/rel
        if not p.is_file():continue
        try:
            rows=read(p)
            if not rows or any(r.get('results_match','').lower()!='true' for r in rows):raise ValueError('Missing/failed correctness field')
            for r in rows:
                col='median_ms' if 'median_ms' in r else 'median_mpi_ms' if 'median_mpi_ms' in r else 'ms' if 'ms' in r else None
                if col:positive(r[col])
            inventory.append(dict(source=rel,kind=kind,sha256=sha(p),rows=len(rows),status='SOURCE CORRECTNESS MARKERS VALID; PRESERVE ORIGINAL SCOPE'))
            # Avoid duplicate MPI summaries when the combined file exists.
            if p.name=='combined-raw.csv' or p.name=='summary.csv' and (repo/'results/phase-07/combined-summary.csv').is_file():continue
            for r in rows:
                metric=r.get('median_ms',r.get('median_mpi_ms',''))
                if metric=='':continue
                metrics.append(dict(source=rel,engine=r.get('mode','MPI' if kind=='MPI_PHASE7' else 'UNKNOWN'),records=r.get('records',''),topology=r.get('topology',r.get('device','')),configuration=r.get('configuration',''),median_ms=metric,speedup=r.get('speedup',''),rank_efficiency=r.get('rank_efficiency',''),worker_efficiency_percent=r.get('worker_efficiency_percent',''),thread_efficiency_percent=r.get('thread_efficiency_percent',''),records_per_second=r.get('records_per_second',''),dataset_sha256=r.get('dataset_sha256','')))
        except (ValueError,OSError,KeyError) as e:inventory.append(dict(source=rel,kind=kind,sha256=sha(p),rows='',status='REJECTED: '+str(e)))
    write(out/'historical-inventory.csv',inventory,['source','kind','sha256','rows','status'])
    write(out/'historical-source-summaries.csv',metrics,['source','engine','records','topology','configuration','median_ms','speedup','rank_efficiency','worker_efficiency_percent','thread_efficiency_percent','records_per_second','dataset_sha256'])
    return inventory,metrics

def cuda_validation_inventory(repo,out):
    """Record the actual validation documents without inventing validation assertions."""
    repo,out=Path(repo),Path(out);rows=[]
    for root in [repo/'results/phase-08/arqam',repo/'results/phase-09/arqam',repo/'results/phase-10/arqam']:
        if not root.exists():continue
        for p in sorted(root.rglob('*')):
            if not p.is_file() or p.name.lower() not in ('validation.md','validation.txt','pass.txt','smoke-result.txt'):continue
            data=p.read_bytes()
            try:
                content=data.decode('utf-16') if data.startswith((b'\xff\xfe',b'\xfe\xff')) else data.decode('utf-8-sig')
            except UnicodeError:content=''
            lines=[x.strip() for x in content.splitlines() if re.search(r'\b(pass(?:ed)?|fail(?:ed|ure|ures)?|error(?:s)?|validat(?:ed|ion)|equivalen(?:t|ce))\b',x,re.I)]
            rows.append(dict(source=p.relative_to(repo).as_posix(),sha256=sha(p),source_validation_lines=' | '.join(lines)[:3000],status='ORIGINAL SOURCE; REVIEW FULL DOCUMENT'))
    write(out/'cuda-validation-inventory.csv',rows,['source','sha256','source_validation_lines','status']);return rows
