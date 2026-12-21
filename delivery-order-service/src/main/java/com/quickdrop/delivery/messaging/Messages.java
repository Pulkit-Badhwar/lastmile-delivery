package com.quickdrop.delivery.messaging;

import com.quickdrop.delivery.order.DeliveryOrder;
import java.math.BigDecimal;
import java.time.LocalDate;

public final class Messages {
    public record AssignmentRequested(String messageId, String orderNo, String zone, LocalDate windowDate,
                                      DeliveryOrder.Slot slot, BigDecimal weightKg) {}
    public record AssignmentResult(String messageId, String orderNo, Outcome outcome, Long riderId, String riderName) {}
    public record OrderClosed(String messageId, String orderNo, Long riderId, String reason) {}
    public enum Outcome { ASSIGNED, NO_RIDER }
}
