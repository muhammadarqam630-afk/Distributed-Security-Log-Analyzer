package com.dsla.distributed.security;

import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.function.Consumer;

/** Structured operational events with no raw packet, log record, or exception text. */
public final class SecurityAudit {
    public enum Event {
        TLS_LISTENING, PLAINTEXT_LISTENING, TLS_REJECTED, PROTOCOL_REJECTED,
        CONNECTION_LIMIT, TLS_JOB_STARTED, TLS_JOB_COMPLETED, TLS_JOB_FAILED
    }

    private static final int MAX_PER_EVENT_PER_MINUTE = 32;
    private record Limit(long minute, int emitted, long suppressed) {}
    private final String actor;
    private final Clock clock;
    private final Consumer<String> sink;
    private final EnumMap<Event, Limit> limits = new EnumMap<>(Event.class);

    public SecurityAudit(String actor) {
        this(actor, Clock.systemUTC(), message ->
                System.getLogger("com.dsla.security.audit").log(System.Logger.Level.INFO, message));
    }

    SecurityAudit(String actor, Clock clock, Consumer<String> sink) {
        this.actor = actor != null && actor.matches("[A-Za-z0-9._-]{1,64}") ? actor : "unknown";
        this.clock = clock;
        this.sink = sink;
    }

    public synchronized void record(Event event) {
        Instant time = clock.instant();
        long minute = Math.floorDiv(time.getEpochSecond(), 60);
        Limit previous = limits.get(event);
        if (previous == null || previous.minute() != minute) {
            limits.put(event, new Limit(minute, 1, 0));
            publish(event, time, previous == null ? 0 : previous.suppressed());
        } else if (previous.emitted() < MAX_PER_EVENT_PER_MINUTE) {
            limits.put(event, new Limit(minute, previous.emitted() + 1, 0));
            publish(event, time, 0);
        } else {
            limits.put(event, new Limit(minute, previous.emitted(), previous.suppressed() + 1));
        }
    }

    private void publish(Event event, Instant time, long suppressed) {
        sink.accept("{\"time\":\"" + time + "\",\"event\":\"" + event + "\",\"actor\":\""
                + actor + "\",\"previousMinuteSuppressed\":" + suppressed + "}");
    }
}
