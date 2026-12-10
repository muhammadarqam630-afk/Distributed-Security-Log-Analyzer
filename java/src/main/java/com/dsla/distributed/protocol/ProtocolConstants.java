package com.dsla.distributed.protocol;

public final class ProtocolConstants {

    private ProtocolConstants() {
    }

    public static final int MAGIC = 0x44534C41;

    public static final int VERSION = 1;

    public static final int TASK_MESSAGE = 1;

    public static final int RESPONSE_MESSAGE = 2;

    public static final int HEARTBEAT_REQUEST = 3;

    public static final int HEARTBEAT_RESPONSE = 4;

    public static final int MAX_PAYLOAD_BYTES =
            16 * 1024 * 1024;

    public static final int MAX_STRING_BYTES = 256;

    public static final int MAX_RECORDS_PER_TASK = 4096;

    public static final int MAX_MAP_ENTRIES = 4096;

    public static final int MAX_PARALLELISM = 32;

    public static final int DEFAULT_PORT = 5001;

    public static final int DEFAULT_CONNECT_TIMEOUT_MS =
            2000;

    public static final int DEFAULT_READ_TIMEOUT_MS =
            15000;

    public static final int DEFAULT_MAX_ATTEMPTS = 3;

    public static final int DEFAULT_TASK_SIZE = 1024;

    public static final int DEFAULT_FAILURE_THRESHOLD = 5;

    public static final int HEADER_BYTES = 11;
}