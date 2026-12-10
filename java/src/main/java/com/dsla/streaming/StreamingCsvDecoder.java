package com.dsla.streaming;

import com.dsla.parser.AuthenticationLogDecoder;
import com.dsla.parser.LogParser;

/** Uses the batch CSV decoder and recognizes headers in rotated files. */
final class StreamingCsvDecoder {
    private static final String HEADER = "timestamp,ip,username,status";
    private final LogParser parser = new LogParser();

    record Record(AuthenticationLogDecoder.Attempt attempt, boolean header) {
        boolean invalid() {
            return attempt == null && !header;
        }
    }

    Record decode(String line) {
        String content = line.startsWith("\uFEFF") ? line.substring(1) : line;
        if (HEADER.equalsIgnoreCase(content.trim())) {
            return new Record(null, true);
        }
        return new Record(AuthenticationLogDecoder.decode(parser.parse(content)), false);
    }
}
