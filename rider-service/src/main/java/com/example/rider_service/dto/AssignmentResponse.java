package com.example.rider_service.dto;

import com.example.rider_service.entity.Assignment;
import com.example.rider_service.entity.AssignmentStatus;

import java.time.Instant;

public record AssignmentResponse(
        Long id,
        String orderNo,
        Long riderId,
        AssignmentStatus status,
        Instant assignedAt,
        Instant closedAt
) {
    public static AssignmentResponse from(Assignment a) {
        return new AssignmentResponse(a.getId(), a.getOrderNo(), a.getRider().getId(),
                a.getStatus(), a.getAssignedAt(), a.getClosedAt());
    }
}