package com.aegis.audit.filter;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RequestIdFilterTest {

    private final RequestIdFilter filter = new RequestIdFilter();

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void reusesInboundRequestIdAndClearsMdcAfterChain() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Request-Id", "req-123.abc_XYZ-9");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> mdcDuringChain = new AtomicReference<>();

        FilterChain chain = (req, res) -> mdcDuringChain.set(MDC.get("requestId"));

        filter.doFilter(request, response, chain);

        assertEquals("req-123.abc_XYZ-9", response.getHeader("X-Request-Id"));
        assertEquals("req-123.abc_XYZ-9", request.getAttribute("requestId"));
        assertEquals("req-123.abc_XYZ-9", mdcDuringChain.get());
        assertNull(MDC.get("requestId"));
    }

    @Test
    void generatesUuidWhenInboundHeaderMissing() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> mdcDuringChain = new AtomicReference<>();

        FilterChain chain = (req, res) -> mdcDuringChain.set(MDC.get("requestId"));

        filter.doFilter(request, response, chain);

        String requestId = response.getHeader("X-Request-Id");
        assertNotNull(requestId);
        assertEquals(requestId, request.getAttribute("requestId"));
        assertEquals(requestId, mdcDuringChain.get());
        assertEquals(requestId, UUID.fromString(requestId).toString());
        assertNull(MDC.get("requestId"));
    }

    @Test
    void rejectsUnsafeInboundHeaderAndGeneratesUuid() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Request-Id", "bad value\r\nX-Injected: 1");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> mdcDuringChain = new AtomicReference<>();

        FilterChain chain = (req, res) -> mdcDuringChain.set(MDC.get("requestId"));

        filter.doFilter(request, response, chain);

        String requestId = response.getHeader("X-Request-Id");
        assertNotNull(requestId);
        assertTrue(!requestId.contains("bad") && !requestId.contains("\r") && !requestId.contains("\n"));
        assertEquals(requestId, UUID.fromString(requestId).toString());
        assertEquals(requestId, mdcDuringChain.get());
        assertNull(MDC.get("requestId"));
    }

    @Test
    void rejectsOverlongInboundHeader() {
        assertNull(RequestIdFilter.normalize("a".repeat(65)));
        assertEquals("abc-123", RequestIdFilter.normalize("  abc-123  "));
    }
}