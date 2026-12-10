package com.dsla.benchmark.profile;

import com.dsla.benchmark.phase5.ForkJoinAdapter;
import com.dsla.cuda.CudaAnalyzer;
import com.dsla.cuda.CudaConfiguration;
import com.dsla.model.AnalysisResult;
import com.dsla.model.LogEntry;
import com.dsla.parallel.MultithreadedAnalyzer;
import com.dsla.producerconsumer.ProducerConsumerAnalyzer;
import com.dsla.sequential.SequentialAnalyzer;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

enum ProfileEngine {
    SEQUENTIAL, MULTITHREADED, PRODUCER_CONSUMER, FORK_JOIN, CUDA;

    AnalysisResult analyze(List<LogEntry> logs, int invalid, int threads, int threshold, Path cuda)
            throws Exception {
        return switch (this) {
            case SEQUENTIAL -> new SequentialAnalyzer(threshold).analyze(logs, invalid);
            case MULTITHREADED -> new MultithreadedAnalyzer(threads, MultithreadedAnalyzer.WorkerMode.RUNNABLE)
                    .analyze(logs, threshold);
            case PRODUCER_CONSUMER -> new ProducerConsumerAnalyzer(threads, 128).analyze(logs, threshold);
            case FORK_JOIN -> new ForkJoinAdapter().analyze(logs, threads, 1024, threshold).result();
            case CUDA -> new CudaAnalyzer(new CudaConfiguration(cuda, 256, 0, threshold, Duration.ofMinutes(5)))
                    .analyze(logs, invalid);
        };
    }
}
