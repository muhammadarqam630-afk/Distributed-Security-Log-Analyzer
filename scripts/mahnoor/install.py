"""Install only additive files. Recoverable: re-run only exact package files after a failed test."""
import argparse, json, pathlib, subprocess, shutil, sys, hashlib, re
from pathlib import Path
BRANCH='mahnoor/phase-8-12-finalization'
BASE='13e5a31'

def git(*args,check=True):
    p=subprocess.run(['git',*map(str,args)],stdout=subprocess.PIPE,stderr=subprocess.PIPE,text=True,encoding='utf-8',errors='replace')
    if check and p.returncode:raise RuntimeError(f'git {args}: {p.stderr or p.stdout}')
    return p

def digest(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def same_file(path,src,expected):
    if not path.is_file():return False
    if digest(path)==expected:return True
    if path.suffix.lower() in ('.java','.py','.ps1','.md','.json'):
        return path.read_bytes().replace(b'\r\n',b'\n')==src.read_bytes().replace(b'\r\n',b'\n')
    return False
def status():
    raw=git('status','--porcelain=v1','-z','--untracked-files=all').stdout
    entries=[]
    for line in raw.split('\0'):
        if not line:continue
        if len(line)<4 or line[0]!='?' or line[1]!='?':raise RuntimeError('Tracked/staged modifications present; preserve them first: '+repr(line))
        entries.append(line[3:])
    return entries

def main():
    parser=argparse.ArgumentParser();parser.add_argument('--kit',required=True);parser.add_argument('--mode',choices=['prepare','commit'],required=True);a=parser.parse_args();kit=Path(a.kit).resolve();repo=Path.cwd();groups=json.loads((kit/'manifest.json').read_text(encoding='utf-8'))['groups'];expected={f['path']:f['sha256'] for group in groups for f in group['files']}
    if not (repo/'java/pom.xml').is_file():raise RuntimeError('Run from repository root')
    if not (repo/'java/src/main/java/com/dsla/mpi/MpiSecurity.java').is_file():raise RuntimeError('Phase 7 MPI source not found; synchronize merged main')
    if not (repo/'java/src/main/java/com/dsla/cuda/CudaAnalyzer.java').is_file():print('WARNING: Arqam CUDA source is not present; final comparison may be partial.')
    name=git('config','user.name').stdout.strip();email=git('config','user.email').stdout.strip()
    if not name or not email or 'mahnoor' not in name.lower():raise RuntimeError('Set your verified Mahnoor Git identity before using this installer')
    print('Git author:',name,'<'+email+'>');branch=git('branch','--show-current').stdout.strip()
    if branch not in ('main',BRANCH):raise RuntimeError('Unexpected branch '+branch)
    if git('merge-base','--is-ancestor',BASE,'HEAD',check=False).returncode:raise RuntimeError('Missing Phase 6 baseline')
    for path,h in expected.items():
        src=kit/path
        if not src.is_file() or digest(src)!=h:raise RuntimeError('Package file integrity failed: '+path)
    if a.mode=='prepare':
        if branch=='main':
            if status():raise RuntimeError('Main must be clean before switching')
            if git('show-ref','--verify','--quiet','refs/heads/'+BRANCH,check=False).returncode==0:git('switch',BRANCH)
            else:git('switch','-c',BRANCH)
        if git('merge-base','--is-ancestor','origin/main','HEAD',check=False).returncode:raise RuntimeError('Your branch does not include current origin/main; synchronize safely before installing')
        for path in status():
            if path not in expected or not same_file(repo/path,kit/path,expected[path]):
                if path=='results/phase-12/mahnoor-install-tests.txt':continue
                raise RuntimeError('Unrelated untracked file; preserve before installing: '+path)
        for path,h in expected.items():
            dest=repo/path
            if dest.exists() and (not same_file(dest,kit/path,h)):raise RuntimeError('Refusing to overwrite '+path)
        for path in expected:
            dest=repo/path
            if not dest.exists():dest.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(kit/path,dest)
        print('PREPARED',len(expected),'additive files. No commits yet.');return
    if branch!=BRANCH:raise RuntimeError('Wrong branch for commits')
    report=repo/'results/phase-12/mahnoor-install-tests.txt'
    if not report.is_file():raise RuntimeError('Missing automated test evidence')
    text=report.read_text(encoding='utf-8-sig',errors='replace')
    counts=re.findall(r'Tests run:\s*(\d+),\s*Failures:\s*0,\s*Errors:\s*0,\s*Skipped:\s*0',text)
    minimum=755 if (repo/'java/src/test/java/com/dsla/cuda/CudaAdapterTest.java').is_file() else 736
    if not counts or int(counts[-1])<minimum or 'BUILD SUCCESS' not in text or 'EVIDENCE UNIT TESTS PASS' not in text:raise RuntimeError('Regression/evidence tests not verified; expected at least '+str(minimum)+' Java tests')
    for path,h in expected.items():
        if not same_file(repo/path,kit/path,h):raise RuntimeError('Package file changed before commit: '+path)
    for path in status():
        if path not in expected and path!=str(report.relative_to(repo)).replace('\\','/'):raise RuntimeError('Unrelated untracked file '+path)
    def commit(files,message):
        git('add','--',*files);rc=git('diff','--cached','--quiet',check=False).returncode
        if rc==1:print(git('commit','-m',message).stdout.strip());return 1
        if rc!=0:raise RuntimeError('Cannot inspect staged changes')
        return 0
    n=0
    for group in groups:n+=commit([f['path'] for f in group['files']],group['message'])
    n+=commit([report.relative_to(repo)],'test(final): preserve actual Maven and evidence validation output')
    print('SOURCE INSTALLATION PASS; new meaningful commits:',n)
if __name__=='__main__':main()
