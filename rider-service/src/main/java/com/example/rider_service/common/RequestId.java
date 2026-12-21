package com.example.rider_service.common;

public final class RequestId {

    public static final String HEADER = "X-Request-Id";
    public static final String MDC_KEY = "requestId";
    public static final String JMS_PROPERTY = "requestId";

    private RequestId() {
    }
}
