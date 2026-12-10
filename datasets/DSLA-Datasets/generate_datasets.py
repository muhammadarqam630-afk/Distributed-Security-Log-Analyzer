"""Generate deterministic synthetic DSLA authentication CSVs; no dependencies."""
import argparse
from datetime import datetime, timedelta
from pathlib import Path

def generate(path, count):
    start = datetime(2026, 1, 1)
    with path.open('w', encoding='utf-8', newline='') as f:
        f.write('timestamp,ip,username,status\n')
        for i in range(count):
            group, slot = divmod(i,100)
            t = (start + timedelta(seconds=i)).isoformat(sep=' ')
            if slot < 10:
                ip, user, status = f'203.0.113.{1+group%200}', f'target{group%100:03d}', 'FAILED'
            elif slot < 20:
                ip, user, status = f'198.51.100.{1+(group*10+slot)%200}', f'user{(group*10+slot)%1000:04d}', 'FAILED'
            else:
                ip, user, status = f'10.1.{(i//250)%250}.{1+i%250}', f'user{i%1000:04d}', 'SUCCESS'
            f.write(f'{t},{ip},{user},{status}\n')
    print(f'{path.name}: {count:,} records, {path.stat().st_size:,} bytes',flush=True)

if __name__ == '__main__':
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('sizes', nargs='*', type=int, default=[100,1000,10000,100000,500000,1000000,2000000,5000000,10000000])
    p.add_argument('--output', type=Path, default=Path(__file__).resolve().parent)
    a=p.parse_args(); a.output.mkdir(parents=True,exist_ok=True)
    for n in a.sizes:
        if n<=0: p.error('sizes must be positive')
        generate(a.output/f'auth_{n}.csv',n)
