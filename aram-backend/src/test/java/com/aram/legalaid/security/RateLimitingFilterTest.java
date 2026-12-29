package com.aram.legalaid.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class RateLimitingFilterTest {

    @Test
    void contactEndpointIsRateLimitedIndependentlyAfterFiveRequests() throws Exception {
        RateLimitingFilter filter = new RateLimitingFilter();
        FilterChain chain = mock(FilterChain.class);

        for (int i = 1; i <= 5; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/support/contact");
            req.setRemoteAddr("203.0.113.10");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, chain);
            assertEquals(200, res.getStatus(), "Request " + i + " should be allowed");
        }

        MockHttpServletRequest blockedReq = new MockHttpServletRequest("POST", "/api/support/contact");
        blockedReq.setRemoteAddr("203.0.113.10");
        MockHttpServletResponse blockedRes = new MockHttpServletResponse();
        filter.doFilter(blockedReq, blockedRes, chain);

        assertEquals(429, blockedRes.getStatus(), "6th contact request within 1 minute should be throttled");
        assertTrue(blockedRes.getContentAsString().contains("support inquiries"));

        // Separate bucket: login endpoint from same IP is still allowed
        MockHttpServletRequest loginReq = new MockHttpServletRequest("POST", "/api/auth/login");
        loginReq.setRemoteAddr("203.0.113.10");
        MockHttpServletResponse loginRes = new MockHttpServletResponse();
        filter.doFilter(loginReq, loginRes, chain);
        assertEquals(200, loginRes.getStatus(), "Auth bucket must stay isolated from contact bucket");
    }
}
