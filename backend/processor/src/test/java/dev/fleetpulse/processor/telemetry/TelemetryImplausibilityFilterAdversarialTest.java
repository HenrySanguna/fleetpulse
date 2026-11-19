package dev.fleetpulse.processor.telemetry;

import dev.fleetpulse.processor.config.FleetpulseTelemetryImplausibilityProperties;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TelemetryImplausibilityFilterAdversarialTest {

    private final TelemetryImplausibilityFilter filter =
        new TelemetryImplausibilityFilter(new FleetpulseTelemetryImplausibilityProperties(300), new SimpleMeterRegistry());
    private final UUID vehicle = UUID.randomUUID();

    private TelemetryMessage at(String instant, double lat, double lon) {
        return new TelemetryMessage(vehicle, Instant.parse(instant), lat, lon, 50.0, 0.0, true);
    }

    @Test
    void rejectsTeleportWithIdenticalTimestamp() {
        assertThat(filter.isPlausible(at("2026-01-01T00:00:00Z", 40.0, -3.0))).isTrue();
        // Same instant, ~5,800 km away: infinite implied speed.
        assertThat(filter.isPlausible(at("2026-01-01T00:00:00Z", 40.7, -74.0))).isFalse();
    }

    @Test
    void acceptsSameInstantResendWithGpsJitter() {
        assertThat(filter.isPlausible(at("2026-01-01T00:00:00Z", 40.0, -3.0))).isTrue();
        assertThat(filter.isPlausible(at("2026-01-01T00:00:00Z", 40.0001, -3.0))).isTrue();
    }

    @Test
    void acceptsNormalDriving() {
        assertThat(filter.isPlausible(at("2026-01-01T00:00:00Z", 40.0, -3.0))).isTrue();
        assertThat(filter.isPlausible(at("2026-01-01T00:01:00Z", 40.01, -3.0))).isTrue();
    }

    @Test
    void acceptsAntimeridianCrossing() {
        assertThat(filter.isPlausible(at("2026-01-01T00:00:00Z", 0.0, 179.999))).isTrue();
        assertThat(filter.isPlausible(at("2026-01-01T00:01:00Z", 0.0, -179.999))).isTrue();
    }

    @Test
    void acceptsPoleCrossing() {
        assertThat(filter.isPlausible(at("2026-01-01T00:00:00Z", 89.9999, 0.0))).isTrue();
        assertThat(filter.isPlausible(at("2026-01-01T00:01:00Z", 89.9999, 180.0))).isTrue();
    }
}
