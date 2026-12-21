package com.quickdrop.delivery.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record DeliverRequest(
        @NotBlank @Schema(example = "4821") String otp,
        @NotBlank @Schema(example = "Bob") String receivedBy) {}
