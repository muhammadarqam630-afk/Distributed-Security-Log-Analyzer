"""Append an isolated README section, never overwrite other contributors' text."""
from pathlib import Path
from install import git,BRANCH
from evidence import read

def main():
    if git('branch','--show-current').stdout.strip()!=BRANCH:raise RuntimeError('Wrong branch')
    if git('diff','--quiet','--','README.md',check=False).returncode!=0 or git('diff','--cached','--quiet',check=False).returncode!=0:raise RuntimeError('README or index contains unrelated changes')
    runs=list(Path('results/phase-12/mahnoor').glob('run-*/RUN-COMPLETE.txt'))
    if not runs:raise RuntimeError('No completed session')
    session=max(runs,key=lambda p:p.stat().st_mtime_ns).parent
    path=Path('README.md');text=path.read_text(encoding='utf-8-sig');marker='<!-- mahnoor-finalization-report -->'
    if marker in text:print('Existing Mahnoor finalization README section retained. New session:',session);return
    r=session.as_posix();rows=read(session/'comparison/summary.csv');engines=', '.join(sorted({x['engine'] for x in rows})) or 'None normalized'
    addition=f'''\n\n{marker}\n## Mahnoor Fatima — Phases 7–12 finalization evidence\n\nMPI core, GPU-independent CUDA evidence validation, optional Java MPI process facade, comparative benchmark orchestration, graphs and submission documentation are implemented. Existing DSLA engines and Arqam's native CUDA implementation remain intact.\n\nNormalized engines in this recorded session: {engines}. Original CUDA benchmark evidence is retained separately where the complete measurement/fingerprint contract is unavailable. The traceability report distinguishes completed validation from pending or omitted requirements, including genuine two-host MPI execution.\n\n- [MPI interface contract](docs/phase-07-interface-contract.md)\n- [CUDA evidence contract](docs/phase-08-mahnoor-cuda-support.md)\n- [Java MPI integration](docs/phase-09-mahnoor-mpi-integration.md)\n- [Comparative benchmark methodology](docs/phase-10-mahnoor-benchmark.md)\n- [Actual comparative results]({r}/documentation/results.md)\n- [Requirement traceability]({r}/documentation/traceability.md)\n- [Individual contribution report]({r}/documentation/individual-contribution.md)\n- [Individual presentation]({r}/documentation/mahnoor-final-presentation.pptx)\n- [Submission and demonstration instructions](docs/phase-12-mahnoor-submission.md)\n'''
    # Preserve the original bytes/newline convention; append only our isolated section.
    with path.open('ab') as f:f.write(addition.encode('utf-8'))
    git('add','--','README.md');print(git('commit','-m','docs(readme): link Mahnoor final evidence and disclose remaining validation limits').stdout.strip())
if __name__=='__main__':main()
