package com.example.rider_service.entity;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

public enum VehicleType {
    BIKE(BigDecimal.valueOf(5)),
    SCOOTER(BigDecimal.valueOf(15)),
    VAN(BigDecimal.valueOf(100));

    private final BigDecimal maxWeight;

    VehicleType(BigDecimal maxWeight) {
        this.maxWeight = maxWeight;
    }

    public BigDecimal getMaxWeight() {
        return maxWeight;
    }

    public static Set<VehicleType> carrying(BigDecimal weightKg) {
        return Arrays.stream(values())
                .filter(v -> v.getMaxWeight().compareTo(weightKg) >= 0)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(VehicleType.class)));
    }
}