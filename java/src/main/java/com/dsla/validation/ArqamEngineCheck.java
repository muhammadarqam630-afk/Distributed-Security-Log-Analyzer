package com.dsla.validation;

import com.dsla.reader.LogReader;
import com.dsla.model.AnalysisResult;
import com.dsla.sequential.SequentialAnalyzer;
import com.dsla.parallel.MultithreadedAnalyzer;
import com.dsla.producerconsumer.ProducerConsumerAnalyzer;
import com.dsla.forkjoin.ForkJoinAnalyzer;
import com.dsla.distributed.analysis.*;
import com.dsla.distributed.coordinator.WorkerRegistry;
import com.dsla.cuda.*;
import com.dsla.benchmark.ResultValidator;
import java.nio.file.Path;

/** Six-engine verification for Arqam; MPI is a separate team integration gate. */
public final class ArqamEngineCheck {
    private static AnalysisResult addReaderInvalid(AnalysisResult r,int invalid){for(int i=0;i<invalid;i++)r.incrementInvalidLogs();return r;}
    private static void check(String name,AnalysisResult reference,AnalysisResult actual){new ResultValidator().requireMatch(reference,actual);System.out.printf("PASS %s: %d records, %d alerts%n",name,actual.getTotalLogs(),actual.getTotalAlerts());}
    public static void main(String[] args) throws Exception {
        if(args.length!=3)throw new IllegalArgumentException("ArqamEngineCheck DATASET CUDA_EXE WORKER_REGISTRY");
        var reader=new LogReader();var logs=reader.readLogs(args[0]);int invalid=reader.getInvalidRecords();
        var reference=new SequentialAnalyzer(5).analyze(logs,invalid);check("Sequential",reference,reference);
        check("Multithreaded",reference,addReaderInvalid(new MultithreadedAnalyzer(4).analyze(logs,5),invalid));
        check("Producer-consumer",reference,addReaderInvalid(new ProducerConsumerAnalyzer(4,128).analyze(logs,5),invalid));
        check("Fork/Join",reference,new ForkJoinAnalyzer(4,128,5).analyze(logs,invalid));
        check("TCP distributed",reference,new DistributedAnalyzer(DistributedConfiguration.defaults(),WorkerRegistry.parse(args[2])).analyze(logs,invalid));
        check("CUDA",reference,new CudaAnalyzer(CudaConfiguration.defaults(Path.of(args[1]))).analyze(logs,invalid));
        System.out.println("SIX-ENGINE STRUCTURED EQUIVALENCE PASS; MPI NOT VERIFIED BY THIS UTILITY");
    }
}
