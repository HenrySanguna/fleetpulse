package dev.fleetpulse.processor.telemetry;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class TelemetryPositionBufferAdversarialTest {

    private TelemetryPositionBuffer buffer;

    @AfterEach
    void stop() {
        if (buffer != null) {
            try {
                buffer.stop();
            } catch (RuntimeException ignored) {
                // writer may still be failing
            }
        }
    }

    private static TelemetryMessage message(int i) {
        return new TelemetryMessage(UUID.randomUUID(), Instant.parse("2026-01-01T00:00:00Z").plusSeconds(i), 1, 1, 10.0, 0.0, true);
    }

    private static TelemetryPositionWriter failingOnce(AtomicBoolean failNext, List<TelemetryMessage> written) {
        return batch -> {
            if (failNext.getAndSet(false)) {
                throw new IllegalStateException("database briefly unavailable");
            }
            written.addAll(batch);
        };
    }

    @Test
    void periodicFlushKeepsRunningAfterOneTransientWriterFailure() {
        List<TelemetryMessage> written = new CopyOnWriteArrayList<>();
        AtomicBoolean failNext = new AtomicBoolean(true);
        buffer = new TelemetryPositionBuffer(1000, Duration.ofMillis(50), failingOnce(failNext, written));
        buffer.start();

        buffer.add(message(1));
        await().atMost(Duration.ofSeconds(2)).until(() -> !failNext.get());

        TelemetryMessage later = message(2);
        buffer.add(later);

        await().atMost(Duration.ofSeconds(3)).untilAsserted(() -> assertThat(written).contains(later));
    }

    @Test
    void transientWriterFailureDoesNotSilentlyDropTheBatch() {
        List<TelemetryMessage> written = new CopyOnWriteArrayList<>();
        AtomicBoolean failNext = new AtomicBoolean(true);
        buffer = new TelemetryPositionBuffer(2, Duration.ofMinutes(10), failingOnce(failNext, written));
        buffer.start();

        TelemetryMessage first = message(1);
        TelemetryMessage second = message(2);
        buffer.add(first);
        try {
            buffer.add(second);
        } catch (RuntimeException ignored) {
            // size-triggered flush failed
        }
        buffer.add(message(3));
        buffer.add(message(4));

        assertThat(written).contains(first, second);
    }

    @Test
    void permanentlyFailingBatchDoesNotStallLaterIngestion() {
        TelemetryMessage poison = message(0);
        List<TelemetryMessage> written = new CopyOnWriteArrayList<>();
        AtomicInteger writerCalls = new AtomicInteger();
        TelemetryPositionWriter writer = batch -> {
            writerCalls.incrementAndGet();
            if (batch.contains(poison)) {
                throw new IllegalStateException("constraint violation");
            }
            written.addAll(batch);
        };
        buffer = new TelemetryPositionBuffer(2, Duration.ofMinutes(10), writer);
        buffer.start();

        buffer.add(poison);
        buffer.add(message(1));
        List<TelemetryMessage> healthy = new ArrayList<>();
        for (int i = 2; i < 102; i++) {
            TelemetryMessage next = message(i);
            healthy.add(next);
            buffer.add(next);
        }

        assertThat(written).containsAll(healthy);
        assertThat(writerCalls.get()).isLessThan(60);
    }
}
