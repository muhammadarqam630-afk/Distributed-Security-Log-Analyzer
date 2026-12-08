import pathlib,csv,re,statistics
R=pathlib.Path('results/phase-06'); D=pathlib.Path('docs/phase-06-benchmarking.md')
def read(p):
    with p.open(encoding='utf-8-sig',newline='') as f:return list(csv.DictReader(f))
def txt(p):
    b=p.read_bytes();return b.decode('utf-16' if b.startswith((b'\xff\xfe',b'\xfe\xff')) else 'utf-8-sig')
def table(rows,keys):
    return ['| '+' | '.join(keys)+' |','| '+' | '.join(['---']*len(keys))+' |']+['| '+' | '.join(str(r[k]).replace('|','\\|').replace('\n',' ') for k in keys)+' |' for r in rows]+['']
def block(p):return ['```text',txt(p).strip(),'```','']
summary=read(R/'combined-summary.csv');raw=read(R/'combined-raw.csv');configs=read(R/'distributed-configurations.csv');network=read(R/'network-summary.csv');attempts=read(R/'combined-attempts.csv')
if any(x['results_match'].lower()!='true' for x in summary+raw):raise ValueError('Security mismatch')
log=txt(R/'test-results.txt'); matches=re.findall(r'Tests run:\s*(\d+),\s*Failures:\s*(\d+),\s*Errors:\s*(\d+),\s*Skipped:\s*(\d+)',log)
if not matches or matches[-1][1:]!=('0','0','0') or 'BUILD SUCCESS' not in log:raise ValueError('Final Maven tests not verified')
if int(matches[-1][0])<399:raise ValueError('Unexpected test count; reconcile baseline and new tests')
if (len(configs),len(summary),len(raw))!=(210,1050,5250):raise ValueError('Unexpected benchmark coverage')
if sum(int(x['runs']) for x in network)!=360:raise ValueError('Unexpected network measurement count')
# Manual fault experiments were explicitly omitted from the revised scope.
shots=['baseline-tests','network-localhost','network-lan','worker-calibration','localhost-workers','lan-workers','five-mode-comparison','weighted-allocation','local-parallelism','global-security','all-tests','performance-graphs','git-commits']
shotroot=pathlib.Path('docs/screenshots/phase-06')
images=[p for p in sorted(shotroot.glob('mahnoor-*.png')) if p.read_bytes()[:8]==b'\x89PNG\r\n\x1a\n']
missing=[name for name in shots if not (shotroot/('mahnoor-'+name+'.png')).is_file() or (shotroot/('mahnoor-'+name+'.png')).read_bytes()[:8]!=b'\x89PNG\r\n\x1a\n']
for topology in ('localhost','lan'):
    matrix=read(R/topology/'matrix.csv');expected=126 if topology=='localhost' else 84
    if len(matrix)!=expected:raise ValueError(f'{topology}: expected {expected} standard configurations, got {len(matrix)}; document any approved revised matrix explicitly')
    for case in ('normal_logins','brute_force','distributed_attack','password_spraying','invalid_records','threshold_boundary'):
        if not (R/'security'/topology/(case+'.txt')).stat().st_size:raise ValueError('Empty security evidence')
    for role in (('coordinator',) if topology=='localhost' else ('coordinator','remote-worker')):
        if not (R/'environment'/topology/(role+'.txt')).is_file():print(f'WARNING: Missing hardware evidence: {topology}/{role}.txt')
graphs=sorted((R/'graphs').glob('*.png'))
if not graphs:raise ValueError('No graphs')
start='<!-- PHASE6-ACTUAL-START -->';end='<!-- PHASE6-ACTUAL-END -->'
lines=[start,'','## Actual verified results','',f'- Tests: {matches[-1][0]}, failures/errors/skipped: 0/0/0.',f'- Configurations: {len(configs)}.',f'- Five-mode summary rows: {len(summary)}.',f'- Measured executions: {len(raw)}.',f'- Distributed attempt rows: {len(attempts)}.',f'- Graphs: {len(graphs)}.','', '### Network measurements','']
lines+=table(network,list(network[0]));lines+=['### Distributed configurations',''];lines+=table(configs,[k for k in configs[0] if k!='directory']);lines+=['### All five-mode summaries',''];lines+=table(summary,['topology','workers','local_mode','local_threads','strategy','threshold','records','mode','median_ms','stddev_ms','speedup','worker_efficiency_percent','thread_efficiency_percent','records_per_second','results_match'])
for topology in ('localhost','lan'):
    rows=[x for x in configs if x['topology']==topology];best=max(rows,key=lambda x:float(x['speedup']));lines += [f'### {topology} observations','',f'- Highest observed distributed speedup: {best["speedup"]} ({best["records"]} records, {best["workers"]} workers, {best["local_mode"]}, {best["strategy"]}).',f'- Distributed faster than paired sequential in {sum(float(x["speedup"])>1 for x in rows)}/{len(rows)} configurations.','']
    groups={}
    for x in rows:groups.setdefault(tuple(x[k] for k in ('workers','local_mode','local_threads','records')), {})[x['strategy']]=x
    ratios=[float(v['EQUAL']['median_ms'])/float(v['WEIGHTED']['median_ms']) for v in groups.values() if set(v)=={'EQUAL','WEIGHTED'}];lines += [f'- Weighted faster in {sum(x>1 for x in ratios)}/{len(ratios)} paired configurations.','- These are observed comparisons, not causal proof or statistical confidence intervals.','']
    for case in ('normal_logins','brute_force','distributed_attack','password_spraying','invalid_records','threshold_boundary'):
        lines += [f'#### {topology}: {case}','']+block(R/'security'/topology/(case+'.txt'))
lines += ['### Fault tolerance scope','', 'Automated fault tolerance integration tests are included in the Maven regression suite. The ten separate manual localhost/LAN fault experiments and the physical worker disconnection experiment were omitted from the revised submission scope; no manual fault pass or recovery claim is made. The unexpected retry during healthy LAN benchmarking and subsequent resumption are documented in [LAN recovery](../results/phase-06/lan/recovery.md).','', '### Experimental environment','']
for p in sorted((R/'environment').rglob('*.txt')):lines += [f'#### {p.parent.name} / {p.stem}','']+block(p)
lines += ['### Raw evidence','', '- [Five-mode raw trials](../results/phase-06/combined-raw.csv)','- [Per-attempt measurements](../results/phase-06/combined-attempts.csv)','- [Maven output](../results/phase-06/test-results.txt)','- [Localhost matrix](../results/phase-06/localhost/matrix.csv)','- [LAN matrix](../results/phase-06/lan/matrix.csv)','', '### Graphs','']
for p in graphs:lines += [f'![{p.stem}](../{p.as_posix()})','']
lines += ['### Screenshots','', 'Available genuine screenshot files are linked below. Missing planned non-fault screenshots: '+(', '.join(missing) if missing else 'none')+'.','']
for p in images:lines += [f'![{p.stem}](screenshots/phase-06/{p.name})','Evidence: '+p.stem.replace('mahnoor-','').replace('-',' ')+'.','']
lines.append(end);content=txt(D);content=re.sub(re.escape(start)+'.*?'+re.escape(end),'',content,flags=re.S);D.write_text(content.rstrip()+'\n\n'+'\n'.join(lines)+'\n',encoding='utf-8');print('Actual documentation written:',D)
