package com.dsla.distributed.model;

public enum ProcessingMode {

    SEQUENTIAL(1),

    MULTITHREADED(2),

    FORK_JOIN(3);

    private final int wireCode;

    ProcessingMode(int wireCode) {

        this.wireCode = wireCode;
    }

    public int wireCode() {

        return wireCode;
    }

    public static ProcessingMode fromWireCode(int code) {

        for (ProcessingMode mode : values()) {

            if (mode.wireCode == code) {

                return mode;
            }
        }

        throw new IllegalArgumentException(
                "Unsupported processing mode: " + code
        );
    }
}