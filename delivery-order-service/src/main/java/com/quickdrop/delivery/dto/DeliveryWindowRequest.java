package com.quickdrop.delivery.dto;

import com.quickdrop.delivery.order.DeliveryOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record DeliveryWindowRequest(
        @NotNull @Future @Schema(example = "2026-12-22") LocalDate date,
        @NotNull DeliveryOrder.Slot slot) {}
