package dev.fleetpulse.api.geofencing;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GeofenceRequestAdversarialTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private static GeofenceRequest polygon(List<GeoPointRequest> vertices) {
        return new GeofenceRequest("zone", GeofenceRuleType.ON_ENTER, null, GeofenceShapeType.POLYGON, vertices, null, null);
    }

    @Test
    void rejectsNullVertexElement() {
        List<GeoPointRequest> vertices = Arrays.asList(new GeoPointRequest(0.0, 0.0), null, new GeoPointRequest(1.0, 1.0));
        assertThat(validator.validate(polygon(vertices))).isNotEmpty();
    }

    @Test
    void rejectsNaNLatitude() {
        List<GeoPointRequest> vertices = List.of(
            new GeoPointRequest(Double.NaN, 0.0), new GeoPointRequest(0.0, 1.0), new GeoPointRequest(1.0, 1.0));
        assertThat(validator.validate(polygon(vertices))).isNotEmpty();
    }

    @Test
    void rejectsOutOfRangeLongitude() {
        List<GeoPointRequest> vertices = List.of(
            new GeoPointRequest(0.0, 180.0001), new GeoPointRequest(0.0, 1.0), new GeoPointRequest(1.0, 1.0));
        assertThat(validator.validate(polygon(vertices))).isNotEmpty();
    }

    @Test
    void rejectsBlankName() {
        GeofenceRequest request = new GeofenceRequest(" \t", GeofenceRuleType.ON_ENTER, null, GeofenceShapeType.CIRCLE,
            null, new GeoPointRequest(0.0, 0.0), 10.0);
        assertThat(validator.validate(request)).isNotEmpty();
    }
}
