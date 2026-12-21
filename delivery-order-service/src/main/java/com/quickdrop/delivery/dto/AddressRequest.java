package com.quickdrop.delivery.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record AddressRequest(
        @NotBlank @Schema(example = "Bob") String name,
        @NotNull @Pattern(regexp = "\\d{10}") @Schema(example = "9876500002") String phone,
        @NotBlank @Schema(example = "5 Marine Dr") String line1,
        @NotNull @Pattern(regexp = "\\d{6}") @Schema(example = "411001") String pincode) {}
