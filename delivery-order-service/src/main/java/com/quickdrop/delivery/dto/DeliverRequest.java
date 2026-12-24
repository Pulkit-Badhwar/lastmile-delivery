package com.quickdrop.delivery.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record DeliverRequest(
        @NotBlank @Pattern(regexp = "\\d{4}") @Schema(example = "4821") String otp,
        @NotBlank @Schema(example = "Bob") String receivedBy) {}
