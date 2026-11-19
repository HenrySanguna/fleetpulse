package dev.fleetpulse.geocore;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class GeoAdversarialTest {

    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");

    private static GeoPoint p(double lat, double lon, int secs) {
        return new GeoPoint(lat, lon, T0.plusSeconds(secs));
    }

    @Test
    void simplifyKeepsFarExcursionOnOutAndBackTrack() {
        // Drive 111 km north and come back to 11 km north of the start: the far
        // turnaround point lies on the start->end great circle but far beyond the
        // chord, so its distance to the segment is ~100 km, not 0.
        List<GeoPoint> track = List.of(p(0.0, 0.0, 0), p(1.0, 0.0, 3600), p(0.1, 0.0, 7200));

        List<GeoPoint> simplified = Geo.simplifyTrack(track, 10.0);

        assertThat(simplified).contains(track.get(1));
    }

    @Test
    void simplifyKeepsClosedLoopShape() {
        // Round trip returning exactly to the start: every intermediate point is
        // kilometres from the (degenerate) chord and must survive.
        List<GeoPoint> track = List.of(
            p(0.0, 0.0, 0), p(0.1, 0.0, 600), p(0.2, 0.0, 1200), p(0.1, 0.0, 1800), p(0.0, 0.0, 2400));

        List<GeoPoint> simplified = Geo.simplifyTrack(track, 10.0);

        assertThat(simplified).contains(track.get(2));
    }

    @Test
    void simplifyDropsNearlyCollinearPoint() {
        List<GeoPoint> track = List.of(p(0.0, 0.0, 0), p(0.5, 0.0000001, 60), p(1.0, 0.0, 120));
        assertThat(Geo.simplifyTrack(track, 10.0)).hasSize(2);
    }

    @Test
    void distanceAcrossAntimeridianIsShort() {
        assertThat(Geo.distanceMeters(p(0, 179.9999, 0), p(0, -179.9999, 0))).isCloseTo(22.2, within(1.0));
    }

    @Test
    void distanceAntipodalIsHalfCircumference() {
        assertThat(Geo.distanceMeters(p(0, 0, 0), p(0, 180, 0))).isCloseTo(Math.PI * 6371000.0, within(1.0));
    }

    @Test
    void speedAtIdenticalTimestampIsUndefinedNotInfinite() {
        assertThat(Geo.speedKmh(p(0, 0, 0), p(1, 1, 0))).isEmpty();
    }
}
