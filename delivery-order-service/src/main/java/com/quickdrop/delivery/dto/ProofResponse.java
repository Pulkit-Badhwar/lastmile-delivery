package com.quickdrop.delivery.dto;

import java.time.Instant;

public record ProofResponse(String receivedBy, Instant deliveredAt) {}
