package com.quickdrop.delivery.messaging;

public final class JmsConfig {
    /** Must match the broker's maxDeliveryAttempts - 1 (see docker-compose.yml). */
    static final int MAX_RETRIES = 3;

    private JmsConfig() {}
}
