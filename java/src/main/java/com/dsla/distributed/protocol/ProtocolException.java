package com.dsla.distributed.protocol;

import java.io.IOException;

public final class ProtocolException extends IOException {

    public ProtocolException(String message) {
        super(message);
    }

    public ProtocolException(
            String message,
            Throwable cause) {

        super(message, cause);
    }
}