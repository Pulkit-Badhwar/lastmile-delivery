package com.example.rider_service.entity;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class VehicleTypeTest {

    @Test
    void bikeCarriesUpToFiveKilos() {
        assertThat(VehicleType.carrying(new BigDecimal("5"))).contains(VehicleType.BIKE);
        assertThat(VehicleType.carrying(new BigDecimal("5.01")))
                .containsExactlyInAnyOrder(VehicleType.SCOOTER, VehicleType.VAN);
    }

    @Test
    void scooterCarriesUpToFifteenKilosAndVanUpToOneHundred() {
        assertThat(VehicleType.carrying(new BigDecimal("15"))).contains(VehicleType.SCOOTER);
        assertThat(VehicleType.carrying(new BigDecimal("15.01"))).containsExactly(VehicleType.VAN);
        assertThat(VehicleType.carrying(new BigDecimal("100"))).containsExactly(VehicleType.VAN);
        assertThat(VehicleType.carrying(new BigDecimal("100.01"))).isEmpty();
    }
}
