package com.example.rider_service.dto;

public record AssignmentResult(
        String messageId,
        String orderNo,
        AssignmentOutcome outcome,
        Long riderId,        // null when NO_RIDER
        String riderName     // null when NO_RIDER
) {
}