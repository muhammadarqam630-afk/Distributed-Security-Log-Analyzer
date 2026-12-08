"""Independently audit Arqam's new same-host seven-engine source evidence.
Requires only Java classes, not MPJ or CUDA. Does not claim a new GPU experiment.
"""
import argparse, collections, json, sys
from pathlib import Path
ROOT=Path(__file__).resolve().parents[3];sys.path.insert(0,str(ROOT/'scripts/mahnoor'))
from evidence import read,write,normalize,group_summary,mpi_rows,marker,sha,FIELDS
from audit_archive import reference
EXPECTED={'SEQUENTIAL','MULTITHREADED','PRODUCER_CONSUMER','FORK_JOIN','DISTRIBUTED','MPI','CUDA'}

def compare_sources(saved,recomputed):
    def signatures(rows):
        return collections.Counter(tuple(r[k] for k in FIELDS) for r in normalize(rows))
    if signatures(saved)!=signatures(recomputed):raise ValueError('Combined raw rows differ from individual engine sources')


def audit(run,root,classes):
    run=Path(run).resolve();marker(run/'PASS.txt');env=json.loads((run/'environment.json').read_text(encoding='utf-8'));result=[];all_rows=[]
    for d in sorted(run.glob('n*')):
        if not d.is_dir():continue
        dataset=d/'input.csv';hash=sha(dataset);expected=reference(root,classes,dataset,5)
        marker(d/'local/validation.txt');marker(d/'cuda/validation.txt')
        local=normalize(read(d/'local/raw.csv'));gpu=normalize(read(d/'cuda/raw.csv'),'CUDA')
        hosts={x['hostname'].lower() for x in read(d/'mpi/deployment.csv')}
        if hosts!={env['hostname'].lower()}:raise ValueError('MPI deployment host differs from benchmark environment')
        mpi,_=mpi_rows(d/'mpi',env['environment'],expected);rows=local+gpu+mpi
        if {x['engine'] for x in rows}!=EXPECTED or any(x['dataset_sha256']!=hash or x['security_sha256']!=expected or x['environment']!=env['environment'] or x['timing_scope']!='parsed_to_global' or int(x['threshold'])!=5 or int(x['records'])!=int(d.name[1:]) for x in rows):raise ValueError('Input/host/threshold/fingerprint mismatch: '+d.name)
        summary=group_summary(rows)
        if len(summary)!=7 or any(x['comparison_status']!='MATCHED' for x in summary):raise ValueError('No compatible baseline for every engine: '+d.name)
        all_rows.extend(rows);result.append(dict(configuration=d.name,records=int(d.name[1:]),engines=len(summary),measured=len(rows),dataset_sha256=hash,security_sha256=expected,status='FULL REFERENCE AND SOURCE CONSISTENCY VERIFIED'))
    if not result:raise ValueError('No matched benchmark folders')
    compare_sources(read(run/'seven-engine-raw.csv'),all_rows)
    return result,group_summary(all_rows)

if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('run',type=Path);p.add_argument('output',type=Path);p.add_argument('--classes',type=Path,default=ROOT/'java/target/classes');a=p.parse_args()
    result,summary=audit(a.run,ROOT,a.classes.resolve());a.output.mkdir(parents=True,exist_ok=False);write(a.output/'verified-configurations.csv',result);write(a.output/'recomputed-summary.csv',summary);print('MATCHED SOURCE AUDIT PASS:',len(result),'datasets; seven engines each. This does not re-execute hardware.')
