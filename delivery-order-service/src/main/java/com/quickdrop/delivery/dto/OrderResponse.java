package com.quickdrop.delivery.dto;

import com.quickdrop.delivery.order.DeliveryOrder;
import com.quickdrop.delivery.order.ProofOfDelivery;
import java.math.BigDecimal;
import java.util.List;

public record OrderResponse(
        String orderNo,
        DeliveryOrder.Status status,
        BigDecimal weightKg,
        AddressRequest address,
        String zone,
        DeliveryWindowRequest window,
        Long riderId,
        String riderName,
        int attemptCount,
        List<AttemptResponse> attempts,
        ProofResponse proof) {

    public static OrderResponse from(DeliveryOrder order, ProofOfDelivery proof) {
        var address = order.getAddress();
        var window = order.getDeliveryWindow();
        return new OrderResponse(
                order.getOrderNo(),
                order.getStatus(),
                order.getWeightKg(),
                new AddressRequest(address.name(), address.phone(), address.line1(), address.pincode()),
                address.zone(),
                new DeliveryWindowRequest(window.date(), window.slot()),
                order.getRiderId(),
                order.getRiderName(),
                order.getAttemptCount(),
                order.getAttempts().stream()
                        .map(attempt -> new AttemptResponse(
                                attempt.getAttemptNo(), attempt.getOutcome(), attempt.getReason(), attempt.getAt()))
                        .toList(),
                proof == null ? null : new ProofResponse(proof.getReceivedBy(), proof.getDeliveredAt()));
    }
}
