"""GPU-independent audit of Arqam's actual CudaBenchmark CSV format.
Recomputes six summary metrics from five measured runs per configuration.
No hardware execution or synthetic result publication occurs here.
"""
import math, statistics, csv, argparse
from pathlib import Path

KEYS=('records','block','requested_grid')
RAW=('actual_grid','iteration','cpu_ms','gpu_end_to_end_ms','h2d_ms','kernel_ms','d2h_ms','init_ms','native_ms','encoding_ms','process_ms','global_detection_ms','equivalent')
METRICS=('cpu_median_ms','gpu_median_ms','speedup','gpu_records_per_second','median_transfer_ms','transfer_fraction_of_end_to_end')

def numeric(value,positive=False):
    x=float(value)
    if not math.isfinite(x) or x<0 or positive and x==0:raise ValueError('Invalid CUDA metric')
    return x

def key(row):
    n,b,g=(int(row[k]) for k in KEYS)
    if n<1 or b<32 or b>1024 or b&(b-1) or not 0<=g<=65535:raise ValueError('Invalid CUDA configuration')
    return n,b,g

def audit(raw, median, samples=5):
    if samples<1 or not raw or not median:raise ValueError('Missing measurements')
    groups={};seen=set()
    for r in raw:
        if not set(KEYS+RAW)<=r.keys():raise ValueError('Missing raw fields')
        k=key(r);n,b,g=k;iteration=int(r['iteration'])
        if not 1<=iteration<=samples or (k,iteration) in seen:raise ValueError('Duplicate or out-of-range iteration')
        seen.add((k,iteration))
        actual=int(r['actual_grid']);expected=g or min(65535,max(1,(n+b-1)//b))
        if actual!=expected or r['equivalent'].lower()!='true':raise ValueError('CUDA grid or equivalence mismatch')
        nums={name:numeric(r[name],name in ('cpu_ms','gpu_end_to_end_ms')) for name in RAW[2:-1]}
        groups.setdefault(k,[]).append(nums)
    if any(len(v)!=samples for v in groups.values()):raise ValueError('Incomplete CUDA configuration')
    outputs=[];summary_keys=set()
    for i,m in enumerate(median,1):
        if not set(KEYS+METRICS)<=m.keys():raise ValueError('Missing median fields')
        k=key(m)
        if k in summary_keys or k not in groups:raise ValueError('Duplicate or unknown summary configuration')
        summary_keys.add(k);rr=groups[k];med=statistics.median
        cpu=med(x['cpu_ms'] for x in rr);gpu=med(x['gpu_end_to_end_ms'] for x in rr)
        computed=(cpu,gpu,cpu/gpu,k[0]*1000/gpu,med(x['h2d_ms']+x['d2h_ms'] for x in rr),med((x['h2d_ms']+x['d2h_ms'])/x['gpu_end_to_end_ms'] for x in rr))
        for name,expected in zip(METRICS,computed):
            value=numeric(m[name]); # raw transfer timings printed to 6 decimals; allow bounded rounding.
            tol=2e-6 if name in ('median_transfer_ms','transfer_fraction_of_end_to_end') else 2e-8
            status='MATCH' if math.isclose(value,expected,rel_tol=1e-7,abs_tol=tol) else 'DIFF: CHECK SOURCE'
            outputs.append(dict(source_row=i,metric=name,samples=samples,reported=value,recomputed=expected,status=status))
    if summary_keys!=set(groups):raise ValueError('Summary omitted raw configuration')
    return outputs

def supports(raw,median):
    return bool(raw and median and set(KEYS+RAW)<=raw[0].keys() and set(KEYS+METRICS)<=median[0].keys())

if __name__=='__main__':
    from evidence import read,write
    p=argparse.ArgumentParser();p.add_argument('directory',type=Path);p.add_argument('output',type=Path);a=p.parse_args()
    rows=audit(read(a.directory/'raw.csv'),read(a.directory/'median.csv'));write(a.output,rows)
    differences=sum(r['status']!='MATCH' for r in rows);print(f'CUDA audit: {len(rows)} metrics, {differences} differences');raise SystemExit(bool(differences))
