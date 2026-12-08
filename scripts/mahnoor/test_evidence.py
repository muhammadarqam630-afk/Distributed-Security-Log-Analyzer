import unittest,tempfile
from pathlib import Path
from evidence import *

def row(**kw):
    return dict(engine='SEQUENTIAL',run='1',records='100',dataset_sha256='a'*64,threshold='5',environment='host',timing_scope='parsed_to_global',warmups='2',runs='1',units='1',unit_kind='thread',elapsed_ns='100',non_compute_residual_ns='',payload_bytes='',security_sha256='b'*64,results_match='true')|kw

class Tests(unittest.TestCase):
    def test_valid(self):self.assertEqual(group_summary([row()])[0]['speedup'],1)
    def test_matched(self):self.assertEqual(group_summary([row(),row(engine='MPI',units='2',unit_kind='rank',elapsed_ns='50')])[1]['speedup'],2)
    def test_cross_host(self):self.assertEqual(group_summary([row(),row(engine='CUDA',environment='other')])[1]['speedup'],'')
    def test_cross_scope(self):self.assertEqual(group_summary([row(),row(engine='CUDA',timing_scope='kernel_only')])[1]['speedup'],'')
    def test_wrong_fingerprint(self):self.assertEqual(group_summary([row(),row(engine='MPI',security_sha256='c'*64)])[1]['speedup'],'')
    def test_wrong_dataset(self):self.assertEqual(group_summary([row(),row(engine='MPI',dataset_sha256='c'*64)])[1]['speedup'],'')
    def test_threshold(self):self.assertEqual(group_summary([row(),row(engine='MPI',threshold='6')])[1]['speedup'],'')
    def test_warmups(self):self.assertEqual(group_summary([row(),row(engine='MPI',warmups='1')])[1]['speedup'],'')
    def test_bad_hash(self):self.assertRaises(ValueError,normalize,[row(dataset_sha256='bad')])
    def test_failed(self):self.assertRaises(ValueError,normalize,[row(results_match='false')])
    def test_zero(self):self.assertRaises(ValueError,normalize,[row(elapsed_ns='0')])
    def test_nan(self):self.assertRaises(ValueError,normalize,[row(elapsed_ns='nan')])
    def test_dup(self):self.assertRaises(ValueError,group_summary,[row(),row()])
    def test_missing(self):self.assertRaises(ValueError,group_summary,[row(runs='2')])
    def test_negative(self):self.assertRaises(ValueError,normalize,[row(payload_bytes='-1')])
    def test_partial_metric(self):self.assertRaises(ValueError,group_summary,[row(runs='2',payload_bytes='0'),row(runs='2',run='2')])
    def test_missing_cuda(self):
        with tempfile.TemporaryDirectory() as d:
            files,metrics,strict=cuda_inventory(Path(d),Path(d)/'out');self.assertEqual((files,metrics,strict),([],[],[]))
    def test_legacy_cuda_retained(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'results/phase-10/arqam/run/median.csv';write(p,[dict(records=100,kernel_ms=1.2)]);files,metrics,strict=cuda_inventory(Path(d),Path(d)/'out');self.assertEqual(len(files),1);self.assertEqual(metrics[0]['value'],1.2);self.assertEqual(strict,[])
    def test_cuda_median_audit(self):
        with tempfile.TemporaryDirectory() as d:
            root=Path(d)/'results/phase-10/arqam/run';write(root/'raw.csv',[dict(records=100,run=1,kernel_ms=1),dict(records=100,run=2,kernel_ms=3)]);write(root/'median.csv',[dict(records=100,median_kernel_ms=2)]);a=audit_cuda_pairs(Path(d),Path(d)/'out');self.assertEqual(a[0]['status'],'MATCH')
    def test_historical_not_normalized(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'results/phase-06/combined-summary.csv';write(p,[dict(mode='SEQUENTIAL',records=100,median_ms=1,results_match='true')]);a,b=historical_inventory(Path(d),Path(d)/'out');self.assertEqual(len(a),1);self.assertEqual(b[0]['dataset_sha256'],'')
    def test_mpi_rank_coverage(self):
        with tempfile.TemporaryDirectory() as d:
            root=Path(d);(root/'validation.txt').write_text('PASS: test fixture');write(root/'run-metadata.csv',[dict(device='multicore',dataset_sha256='a'*64,ranks=2,runs=1,threshold=5,warmups=2,hosts=1)]);write(root/'raw.csv',[dict(run=1,ranks=2,records=100,mpi_ns=50,non_compute_residual_ns=0,payload_bytes=40,security_sha256='b'*64,results_match='true')]);write(root/'ranks.csv',[dict(run=1,rank=0,records=50),dict(run=1,rank=1,records=50)]);write(root/'deployment.csv',[dict(rank=0,hostname='host'),dict(rank=1,hostname='host')]);rows,_=mpi_rows(root,'host','b'*64);self.assertEqual(rows[0]['engine'],'MPI');self.assertRaises(ValueError,mpi_rows,root,'host','c'*64)
if __name__=='__main__':unittest.main()
