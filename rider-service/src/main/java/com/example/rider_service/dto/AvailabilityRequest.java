package com.example.rider_service.dto;

import com.example.rider_service.entity.Slot;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.Set;

public record AvailabilityRequest(
        @NotNull LocalDate date,
        @NotEmpty Set<@NotNull Slot> slots
) {
}