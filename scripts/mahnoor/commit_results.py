"""Stage only the newest completed session; never stage unrelated results."""
import subprocess, pathlib, sys, re
from pathlib import Path
from install import git, BRANCH

def main():
    if git('branch','--show-current').stdout.strip()!=BRANCH:raise RuntimeError('Wrong branch')
    root=Path('results/phase-12/mahnoor');runs=sorted(p.parent for p in root.glob('run-*/RUN-COMPLETE.txt'))
    if not runs:raise RuntimeError('No completed evidence run')
    r=max(runs,key=lambda p:(p/'RUN-COMPLETE.txt').stat().st_mtime_ns);print('Review run:',r)
    if git('diff','--cached','--quiet',check=False).returncode!=0:raise RuntimeError('Unrelated staged changes')
    groups=[('environment','docs(environment): record current Mahnoor execution environment'),('local','perf(comparison): preserve measured five-engine comparison and TCP deployment'),('mpi-adapter','test(mpi): preserve Java facade and shared CLI execution evidence'),('cuda','test(cuda-evidence): inventory imported GPU source and audit original medians'),('comparison','perf(comparison): publish fingerprint-checked raw rows and matched medians'),('graphs','docs(graphs): generate actual performance plots'),('documentation','docs(final): publish results traceability contribution report and session marker')]
    for sub,message in groups:
        p=r/sub
        if not p.exists():continue
        git('add','--',p)
        if sub=='documentation':git('add','--',r/'RUN-COMPLETE.txt')
        rc=git('diff','--cached','--quiet',check=False).returncode
        if rc==1:print(git('commit','-m',message).stdout.strip())
        elif rc!=0:raise RuntimeError('Cannot inspect staged changes')
    print(git('status','--short').stdout);print('Total commits on branch:',git('rev-list','--count','HEAD').stdout.strip());print('Review:',r/'documentation/traceability.md')
if __name__=='__main__':main()
