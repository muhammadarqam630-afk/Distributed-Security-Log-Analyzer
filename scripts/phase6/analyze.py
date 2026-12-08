import csv, statistics, collections, pathlib, math
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt
R=pathlib.Path('results/phase-06'); G=R/'graphs'; G.mkdir(parents=True,exist_ok=True)
def read(p):
    with p.open(encoding='utf-8-sig',newline='') as f:return list(csv.DictReader(f))
def write(p,rows):
    if not rows:raise ValueError(f'No rows: {p}')
    with p.open('w',encoding='utf-8',newline='') as f:
        w=csv.DictWriter(f,fieldnames=list(rows[0]));w.writeheader();w.writerows(rows)
def med(rows,k):return statistics.median(float(x[k]) for x in rows)
def graph(name,xlabel,ylabel,series):
    plt.figure(figsize=(10,5));
    for label,points in series.items():
        points=sorted(points);plt.plot([p[0] for p in points],[p[1] for p in points],marker='o',label=label)
    plt.xlabel(xlabel);plt.ylabel(ylabel);plt.title(name.replace('-',' '));plt.grid(alpha=.3);plt.legend();plt.tight_layout();plt.savefig(G/(name+'.png'),dpi=150);plt.close()
summary=[];raw=[];attempts=[];configs=[]
for topology in ('localhost','lan'):
    matrix=read(R/topology/'matrix.csv');seen=set()
    for c in matrix:
        key=tuple(c[k] for k in ('workers','local_mode','local_threads','records','strategy'))
        if key in seen:raise ValueError('Duplicate config')
        seen.add(key);d=pathlib.Path(c['directory']);s=read(d/'summary.csv');a=read(d/'raw.csv');b=read(d/'attempts.csv');runs=int(c['runs']);modes={'SEQUENTIAL','MULTITHREADED','PRODUCER_CONSUMER','FORK_JOIN','DISTRIBUTED'}
        if len(s)!=5 or {x['mode'] for x in s}!=modes or len(a)!=5*runs or any(x['results_match'].lower()!='true' for x in s+a):raise ValueError(f'Invalid coverage {d}')
        for mode in modes:
            rr=[x for x in a if x['mode']==mode]
            if {int(x['run']) for x in rr}!=set(range(1,runs+1)) or len(rr)!=runs or any(not math.isfinite(float(x['ms'])) or float(x['ms'])<=0 for x in rr):raise ValueError(f'Invalid trials {d}')
        for run in range(1,runs+1):
            rr=[x for x in b if int(x['run'])==run];ids=[x['task_id'] for x in rr]
            if not rr or len(ids)!=len(set(ids)) or any(x['accepted'].lower()!='true' for x in rr) or sum(int(x['records']) for x in rr)!=int(c['records']):raise ValueError(f'Invalid accepted tasks {d}')
        cfg={k:v for k,v in c.items() if k not in ('directory','records','runs')};cfg['configuration']=str(d)
        for row in s:summary.append({**cfg,**row})
        for row in a:raw.append({**cfg,'records':c['records'],**row})
        for row in b:attempts.append({**cfg,'dataset_records':c['records'],**row})
        dist=[x for x in a if x['mode']=='DISTRIBUTED'];dr=next(x for x in s if x['mode']=='DISTRIBUTED');configs.append({**c,'median_ms':dr['median_ms'],'speedup':dr['speedup'],'worker_efficiency_percent':dr['worker_efficiency_percent'],'thread_efficiency_percent':dr['thread_efficiency_percent'],'records_per_second':dr['records_per_second'],'median_residual_ms':med(dist,'residual_ms'),'median_request_bytes':med(dist,'request_bytes'),'median_response_bytes':med(dist,'response_bytes'),'median_rpc_noncompute_ms':med(b,'rpc_noncompute_ms'),'median_max_rpc_ms':med(dist,'max_rpc_ms'),'median_max_compute_ms':med(dist,'max_compute_ms'),'median_imbalance':statistics.median(float(x['imbalance']) for x in dist if x['imbalance']!='NA') if any(x['imbalance']!='NA' for x in dist) else 'NA'})
write(R/'combined-summary.csv',summary);write(R/'combined-raw.csv',raw);write(R/'combined-attempts.csv',attempts);write(R/'distributed-configurations.csv',configs)
# Strong scaling, strategy and local mode comparisons: fixed size/threads per series.
for topology in ('localhost','lan'):
 for size in sorted({int(x['records']) for x in configs if x['topology']==topology}):
    rows=[x for x in configs if x['topology']==topology and int(x['records'])==size]
    for metric in ('median_ms','speedup','worker_efficiency_percent','thread_efficiency_percent','records_per_second','median_residual_ms','median_imbalance'):
        series=collections.defaultdict(list)
        for x in rows:
            if x[metric]!='NA':series[f"{x['local_mode']} t{x['local_threads']} {x['strategy']}"].append((int(x['workers']),float(x[metric])))
        if series:graph(f'{topology}-{size}-{metric}','Worker processes',metric,series)
    # Five modes at a single fixed configuration (no cherry-picking).
    chosen=next(x for x in rows if x['strategy']=='EQUAL' and x['local_mode']=='SEQUENTIAL' and int(x['workers'])==max(int(y['workers']) for y in rows))
    ss=[x for x in summary if x['configuration']==chosen['directory']];plt.figure(figsize=(9,5));plt.bar([x['mode'] for x in ss],[float(x['median_ms']) for x in ss]);plt.xticks(rotation=20);plt.ylabel('Median ms');plt.tight_layout();plt.savefig(G/f'{topology}-{size}-five-modes.png',dpi=150);plt.close()
network=[]
for p in sorted((R/'network').glob('*.csv')):
    for size,rows in __import__('itertools').groupby(sorted(read(p),key=lambda x:int(x['bytes'])),key=lambda x:int(x['bytes'])):
        rr=list(rows);network.append(dict(experiment=p.stem,bytes=size,runs=len(rr),median_rtt_ms=med(rr,'rtt_ms'),median_roundtrip_payload_mbps=med(rr,'roundtrip_payload_mbps')))
if not network:raise ValueError('Missing network results')
write(R/'network-summary.csv',network)
for metric in ('median_rtt_ms','median_roundtrip_payload_mbps'):
    series=collections.defaultdict(list)
    for x in network:series[x['experiment']].append((x['bytes'],x[metric]))
    graph('network-'+metric,'Payload bytes',metric,series)
print('Validated configurations:',len(configs),'summary rows:',len(summary),'raw executions:',len(raw),'attempt rows:',len(attempts),'graphs:',len(list(G.glob('*.png'))))
