package com.example.rider_service.dto;


import com.example.rider_service.entity.VehicleType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record CreateRiderRequest(
        @NotBlank
        String name,

        @NotBlank @Pattern(regexp = "\\d{10}", message = "must be 10 digits")
        String phone,

        @NotBlank
        @Pattern(regexp = "\\d{3}", message = "must be 3 digits")
        String zone,

        @NotNull
        VehicleType vehicleType,

        @Positive
        Integer maxActiveOrders
) {
}