package com.dsla.desktop.backend;

/** Stable desktop-facing names; existing CLI and analyzer names remain unchanged. */
public enum Engine {
    SEQUENTIAL("Sequential"), MULTITHREADED("Multithreaded"),
    PRODUCER_CONSUMER("Producer–Consumer"), FORK_JOIN("Fork/Join"),
    DISTRIBUTED("Java TCP sockets"), MPI("MPI / MPJ Express"), CUDA("CUDA / NVIDIA"),
    ADVANCED_DETECTION("Sequential with advanced detection");
    private final String title;
    Engine(String title) { this.title = title; }
    @Override public String toString() { return title; }
}
