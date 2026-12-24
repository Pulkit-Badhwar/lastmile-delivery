package com.example.rider_service.common;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;

class RequestIdFilterTest {
    private final RequestIdFilter filter = new RequestIdFilter();

    @Test
    void echoesProvidedRequestIdInResponse() throws Exception {
        var request = new MockHttpServletRequest();
        request.addHeader(RequestId.HEADER, "trace-123");
        var response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> {});

        assertEquals("trace-123", response.getHeader(RequestId.HEADER));
    }

    @Test
    void generatesAndReturnsRequestIdWhenMissing() throws Exception {
        var response = new MockHttpServletResponse();

        filter.doFilter(new MockHttpServletRequest(), response, (req, res) -> {});

        String requestId = response.getHeader(RequestId.HEADER);
        assertNotNull(requestId);
        assertFalse(requestId.isBlank());
    }
}
