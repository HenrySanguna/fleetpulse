package dev.fleetpulse.api.security;

import dev.fleetpulse.api.config.FleetpulseRateLimitProperties;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.firewall.StrictHttpFirewall;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class RateLimitFilterAdversarialTest {

    private final FilterChain chain = mock(FilterChain.class);
    private final RateLimitFilter filter = new RateLimitFilter(
        new FleetpulseRateLimitProperties(3, 2, 5, 100, Duration.ofMinutes(10)));

    private int call(String method, String uri) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        request.setRemoteAddr("10.0.0.9");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);
        return response.getStatus();
    }

    @Test
    void percentEncodedLoginPathIsStillProcessedAsLoginBySpringSecurity() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/%6Cogin");
        new StrictHttpFirewall().getFirewalledRequest(request);
        assertThat(PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/login").matches(request)).isTrue();
    }

    @Test
    void percentEncodedLoginPathIsRateLimited() throws Exception {
        for (int i = 0; i < 3; i++) {
            call("POST", "/%6Cogin");
        }
        assertThat(call("POST", "/%6Cogin")).isEqualTo(429);
    }

    @Test
    void percentEncodedApiPathIsRateLimited() throws Exception {
        for (int i = 0; i < 5; i++) {
            call("GET", "/%61pi/fleet/state");
        }
        assertThat(call("GET", "/%61pi/fleet/state")).isEqualTo(429);
    }

    @Test
    void mixedCaseLoginIsNotTreatedAsLogin() throws Exception {
        // Sanity: "/LOGIN" is not the login endpoint, so not limiting it is fine.
        for (int i = 0; i < 10; i++) {
            assertThat(call("POST", "/LOGIN")).isEqualTo(200);
        }
    }

    @Test
    void sharedBucketAcrossLoginAndApiDoesNotLeak() throws Exception {
        for (int i = 0; i < 3; i++) {
            call("POST", "/login");
        }
        assertThat(call("GET", "/api/fleet/state")).isEqualTo(200);
    }
}
