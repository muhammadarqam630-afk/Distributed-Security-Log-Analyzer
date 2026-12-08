import unittest,tempfile,copy
from pathlib import Path
from evidence import *
from cuda_audit import audit, METRICS
from test_evidence import row

def cuda_fixture():
    raw=[]
    for i in range(1,6):
        raw.append(dict(records='100',block='128',requested_grid='0',actual_grid='1',iteration=str(i),cpu_ms='2',gpu_end_to_end_ms='4',h2d_ms='.1',d2h_ms='.3',kernel_ms='1',init_ms='.1',native_ms='2',encoding_ms='.1',process_ms='3',global_detection_ms='.2',equivalent='true'))
    median=[dict(records='100',block='128',requested_grid='0',cpu_median_ms='2',gpu_median_ms='4',speedup='.5',gpu_records_per_second='25000',median_transfer_ms='.4',transfer_fraction_of_end_to_end='.1')]
    return raw,median

class CudaAuditTests(unittest.TestCase):
    def test_six_metrics(self):
        rows=audit(*cuda_fixture());self.assertEqual(len(rows),6);self.assertTrue(all(r['status']=='MATCH' for r in rows))
    def test_derived_speedup(self):
        r,m=cuda_fixture();m[0]['speedup']='1';self.assertEqual([x['metric'] for x in audit(r,m) if x['status']!='MATCH'],['speedup'])
    def test_transfer_fraction(self):
        r,m=cuda_fixture();m[0]['transfer_fraction_of_end_to_end']='.5';self.assertEqual([x['metric'] for x in audit(r,m) if x['status']!='MATCH'],['transfer_fraction_of_end_to_end'])
    def test_missing_iteration(self):
        r,m=cuda_fixture();self.assertRaises(ValueError,audit,r[:-1],m)
    def test_duplicate_iteration(self):
        r,m=cuda_fixture();self.assertRaises(ValueError,audit,r+[r[0]],m)
    def test_failed_equivalence(self):
        r,m=cuda_fixture();r[0]['equivalent']='false';self.assertRaises(ValueError,audit,r,m)
    def test_wrong_grid(self):
        r,m=cuda_fixture();r[0]['actual_grid']='2';self.assertRaises(ValueError,audit,r,m)
    def test_nonfinite_kernel(self):
        r,m=cuda_fixture();r[0]['kernel_ms']='inf';self.assertRaises(ValueError,audit,r,m)
    def test_negative_transfer(self):
        r,m=cuda_fixture();r[0]['h2d_ms']='-1';self.assertRaises(ValueError,audit,r,m)
    def test_duplicate_summary(self):
        r,m=cuda_fixture();self.assertRaises(ValueError,audit,r,m+m)
    def test_unknown_summary(self):
        r,m=cuda_fixture();m[0]['records']='101';self.assertRaises(ValueError,audit,r,m)
    def test_missing_summary(self):
        r,m=cuda_fixture();other=[x|{'requested_grid':'2','actual_grid':'2'} for x in r];self.assertRaises(ValueError,audit,r+other,m)
    def test_real_schema_dispatched(self):
        with tempfile.TemporaryDirectory() as d:
            root=Path(d)/'results/phase-10/arqam/run';r,m=cuda_fixture();write(root/'raw.csv',r);write(root/'median.csv',m);a=audit_cuda_pairs(Path(d),Path(d)/'out');self.assertEqual(len(a),6);self.assertTrue(all(x['status']=='MATCH' for x in a))

class ComparisonIntegrityTests(unittest.TestCase):
    def test_record_count_mismatch(self):
        s=group_summary([row(),row(engine='MPI',records='101',units='4',unit_kind='rank')]);self.assertEqual(s[1]['speedup'],'')
    def test_integer_canonicalization(self):
        s=group_summary([row(),row(engine='MPI',threshold='05',units='04',unit_kind='rank')]);self.assertEqual(s[1]['speedup'],1);self.assertEqual(s[1]['units'],'4')
    def test_invalid_unit(self):self.assertRaises(ValueError,normalize,[row(unit_kind='bogus')])
    def test_rank_telemetry(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d);(p/'validation.txt').write_text('PASS: fixture');write(p/'run-metadata.csv',[dict(device='multicore',dataset_sha256='a'*64,ranks=2,runs=1,threshold=5,warmups=2,hosts=1)]);write(p/'deployment.csv',[dict(rank=i,hostname='h') for i in range(2)])
            raw=[dict(run=1,ranks=2,records=100,mpi_ns=50,max_rank_compute_ns=10,non_compute_residual_ns=40,payload_bytes=20,security_sha256='b'*64,results_match='true')];write(p/'raw.csv',raw)
            ranks=[dict(run=1,rank=i,records=50,tasks=1,compute_ns=10,payload_bytes=10,p2p_call_ns=2) for i in range(2)];write(p/'ranks.csv',ranks);self.assertEqual(len(mpi_rows(p,'h','b'*64)[0]),1)
            for field,value in [('records',-50),('tasks',0),('compute_ns',11),('payload_bytes',9),('p2p_call_ns',-1)]:
                bad=copy.deepcopy(ranks);bad[0][field]=value;write(p/'ranks.csv',bad);self.assertRaises(ValueError,mpi_rows,p,'h','b'*64)

if __name__=='__main__':unittest.main()
