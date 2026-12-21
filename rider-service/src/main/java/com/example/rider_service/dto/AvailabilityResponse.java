package com.example.rider_service.dto;

import com.example.rider_service.entity.Slot;

import java.time.LocalDate;
import java.util.Set;

public record AvailabilityResponse(
        Long riderId,
        LocalDate date,
        Set<Slot> slots   // all slots the rider now has for that date
) {
}