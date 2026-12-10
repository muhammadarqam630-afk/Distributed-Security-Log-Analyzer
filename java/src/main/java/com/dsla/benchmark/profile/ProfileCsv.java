package com.dsla.benchmark.profile;

import java.io.IOException;
import java.io.Writer;

/** Versioned tables consumed by the benchmark tooling and external visualizations. */
final class ProfileCsv {
    static final int VERSION = 1;
    static final String SCOPE = "parsed_to_global";

    private ProfileCsv() {}

    static void writeHeaders(Writer trials, Writer gc) throws IOException {
        row(trials, "schema_version", "engine", "records", "threads", "threshold", "trial", "timing_scope",
                "environment", "dataset_sha256", "security_sha256", "wall_ns", "process_cpu_ns",
                "process_cpu_percent", "heap_before_bytes", "heap_after_bytes", "heap_peak_sample_bytes",
                "heap_committed_bytes", "heap_limit_bytes", "nonheap_peak_sample_bytes", "heap_samples");
        row(gc, "schema_version", "trial", "collector", "collections", "collection_ms");
    }

    static void writeTrial(Writer trials, Writer gc, ProfileEngine engine, int records, int threads,
                           int threshold, int trial, String environment, String dataset, String security,
                           JvmProfiler.Reading<?> reading) throws IOException {
        row(trials, VERSION, engine, records, threads, threshold, trial, SCOPE, environment, dataset,
                security, reading.wallNanos(), measure(reading.cpuNanos()), measure(reading.cpuUtilizationPercent()),
                reading.before().heapUsedBytes(), reading.after().heapUsedBytes(), reading.peak().heapUsedBytes(),
                reading.after().heapCommittedBytes(), measure(reading.after().heapLimitBytes()),
                reading.peak().nonHeapUsedBytes(), reading.peak().samples());
        for (var entry : reading.collectors().entrySet()) {
            row(gc, VERSION, trial, entry.getKey(), measure(entry.getValue().collections()),
                    measure(entry.getValue().collectionMillis()));
        }
    }

    static void row(Writer output, Object... fields) throws IOException {
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) {
                output.write(',');
            }
            String text = fields[i].toString();
            if (text.indexOf(',') >= 0 || text.indexOf('"') >= 0 || text.indexOf('\n') >= 0
                    || text.indexOf('\r') >= 0) {
                output.write('"');
                output.write(text.replace("\"", "\"\""));
                output.write('"');
            } else {
                output.write(text);
            }
        }
        output.write('\n');
    }

    private static Object measure(long value) {
        return value < 0 ? "" : value;
    }

    private static Object measure(double value) {
        return Double.isFinite(value) ? value : "";
    }
}
