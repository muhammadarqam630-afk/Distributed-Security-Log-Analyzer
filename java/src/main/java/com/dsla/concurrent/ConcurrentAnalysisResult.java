package com.dsla.concurrent;

import com.dsla.model.AnalysisResult;
import com.dsla.model.LogEntry;
import com.dsla.sequential.SequentialAnalyzer;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.ArrayList;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public final class ConcurrentAnalysisResult {

    private final AtomicInteger totalLogs =
            new AtomicInteger();

    private final AtomicInteger successfulLogins =
            new AtomicInteger();

    private final AtomicInteger failedLogins =
            new AtomicInteger();

    private final AtomicInteger invalidLogs =
            new AtomicInteger();

    private final ConcurrentHashMap<String, Integer>
            failuresByIp = new ConcurrentHashMap<>();

    private final ConcurrentHashMap<String, Integer>
            failuresByUsername = new ConcurrentHashMap<>();

    private final ConcurrentHashMap<Long, LogEntry>
            records = new ConcurrentHashMap<>();

    private final ReentrantReadWriteLock lock =
            new ReentrantReadWriteLock();

    public void record(long index, LogEntry log) {

        if (index < 0) {
            throw new IllegalArgumentException(
                "Record index cannot be negative"
            );
        }

        Objects.requireNonNull(log, "Log cannot be null");

        lock.readLock().lock();

        try {

            if (records.putIfAbsent(index, log) != null) {

                throw new IllegalStateException(
                    "Duplicate record index: " + index
                );
            }

            totalLogs.incrementAndGet();

            if (log.isSuccessfulLogin()) {

                successfulLogins.incrementAndGet();

            } else if (log.isFailedLogin()
                    && log.getIpAddress() != null
                    && !log.getIpAddress().isBlank()
                    && log.getUsername() != null
                    && !log.getUsername().isBlank()) {

                failedLogins.incrementAndGet();

                failuresByIp.merge(
                    log.getIpAddress(),
                    1,
                    Integer::sum
                );

                failuresByUsername.merge(
                    log.getUsername(),
                    1,
                    Integer::sum
                );

            } else {

                invalidLogs.incrementAndGet();
            }

        } finally {

            lock.readLock().unlock();
        }
    }

    public void recordInvalidLog() {

        lock.readLock().lock();

        try {

            invalidLogs.incrementAndGet();

            totalLogs.incrementAndGet();

        } finally {

            lock.readLock().unlock();
        }
    }

    public Snapshot snapshot() {

        lock.writeLock().lock();

        try {

            Map<Long, LogEntry> ordered =
                    new TreeMap<>(records);

            return new Snapshot(
                totalLogs.get(),
                successfulLogins.get(),
                failedLogins.get(),
                invalidLogs.get(),
                Map.copyOf(failuresByIp),
                Map.copyOf(failuresByUsername),
                List.copyOf(ordered.values())
            );

        } finally {

            lock.writeLock().unlock();
        }
    }

    public AnalysisResult toAnalysisResult() {

        return toAnalysisResult(5);
    }

    public AnalysisResult toAnalysisResult(
            int failureThreshold) {

        if (failureThreshold < 1) {

            throw new IllegalArgumentException(
                "Threshold must be positive"
            );
        }

        Snapshot data = snapshot();

        SequentialAnalyzer analyzer =
                new SequentialAnalyzer(failureThreshold);

        AnalysisResult result = analyzer.analyze(
            data.orderedLogs()
        );

        int externallyInvalidRecords =
                data.totalLogs()
                - data.orderedLogs().size();

        for (int i = 0; i < externallyInvalidRecords; i++) {

            result.incrementInvalidLogs();
        }

        result.setExecutionMode(
            "Producer-Consumer"
        );

        return result;
    }

    public int getTotalLogs() {
        return snapshot().totalLogs();
    }

    public int getSuccessfulLogins() {
        return snapshot().successfulLogins();
    }

    public int getFailedLogins() {
        return snapshot().failedLogins();
    }

    public int getInvalidLogs() {
        return snapshot().invalidLogs();
    }

    public Map<String, Integer> getFailuresByIp() {
        return snapshot().failuresByIp();
    }

    public Map<String, Integer> getFailuresByUsername() {
        return snapshot().failuresByUsername();
    }

    public List<LogEntry> getOrderedLogs() {
        return snapshot().orderedLogs();
    }

    public record Snapshot(
            int totalLogs,
            int successfulLogins,
            int failedLogins,
            int invalidLogs,
            Map<String, Integer> failuresByIp,
            Map<String, Integer> failuresByUsername,
            List<LogEntry> orderedLogs) {

        public Snapshot {

            failuresByIp = Map.copyOf(failuresByIp);

            failuresByUsername =
                    Map.copyOf(failuresByUsername);

            orderedLogs = List.copyOf(orderedLogs);
        }

        public int validLogs() {

            return successfulLogins + failedLogins;
        }
    }
}