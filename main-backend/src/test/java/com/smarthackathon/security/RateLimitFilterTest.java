package com.smarthackathon.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitFilterTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void allowsRequestsUpToTheLimit() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(objectMapper, 2, 60);

        assertThat(call(filter, "10.0.0.1")).isEqualTo(200);
        assertThat(call(filter, "10.0.0.1")).isEqualTo(200);
    }

    @Test
    void rejectsRequestsOverTheLimitWithAJsonEnvelope() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(objectMapper, 2, 60);

        call(filter, "10.0.0.2");
        call(filter, "10.0.0.2");
        MockHttpServletResponse response = callWithResponse(filter, "10.0.0.2");

        assertThat(response.getStatus()).isEqualTo(429);
        assertThat(response.getHeader("Retry-After")).isNotNull();
        assertThat(response.getContentAsString()).contains("\"success\":false");
        assertThat(response.getContentAsString()).contains("RATE_LIMITED");
    }

    @Test
    void limitsAreIndependentPerIp() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(objectMapper, 1, 60);

        assertThat(call(filter, "10.0.0.3")).isEqualTo(200);
        assertThat(call(filter, "10.0.0.3")).isEqualTo(429);
        assertThat(call(filter, "10.0.0.4")).isEqualTo(200);
    }

    private int call(RateLimitFilter filter, String remoteAddress) throws Exception {
        return callWithResponse(filter, remoteAddress).getStatus();
    }

    private MockHttpServletResponse callWithResponse(
            RateLimitFilter filter, String remoteAddress) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/health");
        request.setRemoteAddr(remoteAddress);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }
}
