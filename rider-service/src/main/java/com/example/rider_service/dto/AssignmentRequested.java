package com.example.rider_service.dto;
import com.example.rider_service.entity.Slot;

import java.math.BigDecimal;
import java.time.LocalDate;

public record AssignmentRequested(
        String messageId,
        String orderNo,
        String zone,
        LocalDate windowDate,
        Slot slot,
        BigDecimal weightKg
) {
}