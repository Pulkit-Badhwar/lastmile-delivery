package com.quickdrop.delivery.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record CreateOrderRequest(
        @NotNull @DecimalMin("0.1") @DecimalMax("100") @Schema(example = "2.0") BigDecimal weightKg,
        @NotNull @Valid AddressRequest address,
        @NotNull @Valid DeliveryWindowRequest window) {}
