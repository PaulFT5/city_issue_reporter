package com.cityissues.dashboard.consumer;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/** Counters since this process started: shows the replay happening after a restart. */
@Component
public class ReplayStatus {

    public record Snapshot(Instant startedAt, long eventsApplied, long eventsSkipped,
                           long lastOffset, Instant lastEventAt) {
    }

    private final Instant startedAt = Instant.now();
    private final AtomicLong applied = new AtomicLong();
    private final AtomicLong skipped = new AtomicLong();
    private final AtomicLong lastOffset = new AtomicLong(-1);
    private final AtomicReference<Instant> lastEventAt = new AtomicReference<>();

    void applied(long offset, Instant occurredAt) {
        applied.incrementAndGet();
        lastOffset.set(offset);
        lastEventAt.set(occurredAt);
    }

    void skipped(long offset) {
        skipped.incrementAndGet();
        lastOffset.set(offset);
    }

    public Snapshot snapshot() {
        return new Snapshot(startedAt, applied.get(), skipped.get(), lastOffset.get(), lastEventAt.get());
    }
}
