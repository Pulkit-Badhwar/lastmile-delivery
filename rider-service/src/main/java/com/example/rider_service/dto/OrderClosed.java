package com.example.rider_service.dto;

public record OrderClosed(
        String messageId,
        String orderNo,
        Long riderId,
        CloseReason reason
) {
}