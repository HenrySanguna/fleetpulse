package dev.fleetpulse.processor.telemetry;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TelemetryPayloadParserAdversarialTest {

    private static final String TOPIC = "fleet/org-1/vehicle/" + UUID.randomUUID() + "/telemetry";
    private final TelemetryPayloadParser parser = new TelemetryPayloadParser();

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"recordedAt\":\"2026-01-01T00:00:00Z\",\"lat\":\"NaN\",\"lon\":10.0}",
        "{\"recordedAt\":\"2026-01-01T00:00:00Z\",\"lat\":10.0,\"lon\":\"NaN\"}",
        "{\"recordedAt\":\"2026-01-01T00:00:00Z\",\"lat\":10.0,\"lon\":10.0,\"speedKmh\":\"NaN\"}",
        "{\"recordedAt\":\"2026-01-01T00:00:00Z\",\"lat\":10.0,\"lon\":10.0,\"speedKmh\":\"Infinity\"}",
        "{\"recordedAt\":\"2026-01-01T00:00:00Z\",\"lat\":10.0,\"lon\":10.0,\"heading\":\"NaN\"}"
    })
    void rejectsNonFiniteNumbers(String payload) {
        assertThatThrownBy(() -> parser.parse(TOPIC, payload))
            .isInstanceOf(MalformedTelemetryPayloadException.class);
    }

    @Test
    void rejectsJsonNullPayloadWithTheContractException() {
        assertThatThrownBy(() -> parser.parse(TOPIC, "null"))
            .isInstanceOf(MalformedTelemetryPayloadException.class);
    }

    @Test
    void rejectsOutOfRangeLatitude() {
        assertThatThrownBy(() -> parser.parse(TOPIC, "{\"recordedAt\":\"2026-01-01T00:00:00Z\",\"lat\":90.0001,\"lon\":0}"))
            .isInstanceOf(MalformedTelemetryPayloadException.class);
    }

    @Test
    void rejectsTopicWithExtraLevels() {
        assertThatThrownBy(() -> parser.parse("fleet/o/vehicle/" + UUID.randomUUID() + "/telemetry/x",
            "{\"recordedAt\":\"2026-01-01T00:00:00Z\",\"lat\":1,\"lon\":1}"))
            .isInstanceOf(MalformedTelemetryPayloadException.class);
    }

    @Test
    void rejectsControlCharacterGarbage() {
        assertThatThrownBy(() -> parser.parse(TOPIC, "\u0000�{"))
            .isInstanceOf(MalformedTelemetryPayloadException.class);
    }
}
