package com.quickdrop.delivery.dto;

import com.quickdrop.delivery.order.DeliveryAttempt;
import java.time.Instant;

public record AttemptResponse(int attemptNo, DeliveryAttempt.Outcome outcome, String reason, Instant at) {}
