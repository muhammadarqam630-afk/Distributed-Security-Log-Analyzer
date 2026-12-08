"""Audit genuine archived evidence without rerunning performance experiments.
When the exact input can be recovered, recompute the full sequential fingerprint.
"""
import argparse, datetime, hashlib, re, subprocess, sys, tempfile, uuid
from pathlib import Path
ROOT=Path(__file__).resolve().parents[3]
sys.path.insert(0,str(ROOT/'scripts/mahnoor'))
from evidence import read,write,audit_cuda_pairs,mpi_rows,sha


def java_call(root,classes,*args):
    p=subprocess.run(['java','-cp',str(classes),*map(str,args)],cwd=root,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,encoding='utf-8',errors='replace',timeout=180)
    if p.returncode:raise RuntimeError('Java reference failed: '+p.stdout[-1000:])
    return p.stdout


def exact_input(root,classes,temp,meta,records):
    """Recover the original benchmark input only if its byte hash matches the evidence."""
    expected=meta['dataset_sha256'];name=meta['dataset'].replace('\\','/').rsplit('/',1)[-1]
    candidate=root/'datasets/generated'/name
    if candidate.is_file() and sha(candidate)==expected:return candidate,'original dataset available'
    m=re.fullmatch(r'mpi-(\d+)-seed42\.csv',name)
    if not m or int(m.group(1))!=records or not 1<=records<=1_000_000:
        raise ValueError('No exact input and no supported deterministic reconstruction recipe')
    candidate=temp/name
    if not candidate.exists():java_call(root,classes,'com.dsla.app.Main','generate',candidate,records,42)
    data=candidate.read_bytes();lf=data.replace(b'\r\n',b'\n')
    for label,raw in [('as generated',data),('LF',lf),('CRLF',lf.replace(b'\n',b'\r\n'))]:
        if hashlib.sha256(raw).hexdigest()==expected:
            exact=temp/(expected+'.csv')
            exact.write_bytes(raw)
            return exact,'seed42 reconstruction; exact SHA-256 match ('+label+')'
    raise ValueError('Reconstructed dataset did not match the archived SHA-256')


def reference(root,classes,path,threshold):
    result=java_call(root,classes,'com.dsla.finalbench.ComparisonMain','reference',path,threshold)
    m=re.search(r'DSLA_REFERENCE_SHA256=([a-f0-9]{64})',result)
    if not m:raise ValueError('Missing independent reference fingerprint')
    return m.group(1)


def main():
    p=argparse.ArgumentParser();p.add_argument('--repo',type=Path,default=ROOT);p.add_argument('--classes',type=Path);p.add_argument('--output',type=Path);p.add_argument('--internal-only',action='store_true');a=p.parse_args()
    root=a.repo.resolve();classes=(a.classes or root/'java/target/classes').resolve()
    if not a.internal_only and not (classes/'com/dsla/finalbench/ComparisonMain.class').is_file():p.error('Compile Maven classes first or use --internal-only')
    out=a.output or root/'results/quality/mahnoor'/('audit-'+datetime.datetime.now(datetime.timezone.utc).strftime('%Y%m%dT%H%M%S')+'-'+uuid.uuid4().hex[:8]);out.mkdir(parents=True,exist_ok=False)
    rows=audit_cuda_pairs(root,out);mpi=[];cache={}
    with tempfile.TemporaryDirectory(prefix='dsla-audit-') as tmp:
        for matrix in ('benchmark','benchmark-r8'):
            for meta_path in sorted((root/'results/phase-07'/matrix).rglob('run-metadata.csv')):
                src=meta_path.parent;count=0;status='';method='';digest=''
                try:
                    raw=read(src/'raw.csv');m,=read(meta_path);ref=raw[0]['security_sha256']
                    normalized,_=mpi_rows(src,'archived',ref);count=len(normalized)
                    if a.internal_only:status='INTERNAL TELEMETRY VERIFIED; INDEPENDENT REFERENCE NOT RECOMPUTED'
                    else:
                        k=(m['dataset_sha256'],int(m['threshold']))
                        if k not in cache:
                            path,method=exact_input(root,classes,Path(tmp),m,int(raw[0]['records']))
                            cache[k]=(reference(root,classes,path,k[1]),method)
                        digest,method=cache[k]
                        if digest!=ref:raise ValueError('Independent full sequential fingerprint mismatch')
                        mpi_rows(src,'archived',digest)
                        status='FULL REFERENCE AND INTERNAL TELEMETRY VERIFIED'
                except (ValueError,KeyError,OSError,IndexError,RuntimeError,subprocess.TimeoutExpired) as e:status='REJECTED OR NOT VERIFIED: '+str(e)
                mpi.append(dict(source=src.relative_to(root).as_posix(),metadata_sha256=sha(meta_path),measured_rows=count,reference_sha256=digest,input_method=method,status=status))
    write(out/'mpi-audit.csv',mpi,['source','metadata_sha256','measured_rows','reference_sha256','input_method','status'])
    summary=['# Archived performance evidence audit','',f'CUDA audit rows: {len(rows)}',f'CUDA metric matches: {sum(r["status"]=="MATCH" for r in rows)}',f'MPI configurations inventoried: {len(mpi)}',f'MPI internal telemetry passes: {sum(r["status"].startswith(("INTERNAL","FULL")) for r in mpi)}',f'MPI independent full sequential references verified: {sum(r["status"].startswith("FULL") for r in mpi)}','', 'This is an audit of existing files, not a fresh hardware experiment. CUDA summary calculations are recomputed from raw timing samples. MPI reference verification uses exact input SHA-256, including line endings, before computing the existing global security fingerprint. Internal-only mode cannot establish that reference. Two-host MPI and physical fault evidence remain separate requirements.']
    (out/'audit.md').write_text('\n'.join(summary)+'\n',encoding='utf-8');print('\n'.join(summary));print('Evidence:',out)
if __name__=='__main__':main()
