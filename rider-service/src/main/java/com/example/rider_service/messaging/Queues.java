package com.example.rider_service.messaging;

public final class Queues {

    public static final String ASSIGNMENT_REQUESTED = "ld.assignment.requested";
    public static final String ASSIGNMENT_RESULT = "ld.assignment.result";
    public static final String ORDER_CLOSED = "ld.order.closed";
    public static final String DEAD_LETTER = "DLQ";

    private Queues() {
    }
}