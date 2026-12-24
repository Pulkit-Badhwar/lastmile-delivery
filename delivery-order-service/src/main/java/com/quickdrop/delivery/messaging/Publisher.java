package com.quickdrop.delivery.messaging;

import com.quickdrop.delivery.order.DeliveryOrder;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import com.quickdrop.delivery.repo.OutboxMessageRepository;

import java.time.Instant;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class Publisher {
    private final OutboxMessageRepository outbox;
    private final ObjectMapper mapper;

    public void assignmentRequested(DeliveryOrder o) {
        String messageId = UUID.randomUUID().toString();
        enqueue("ld.assignment.requested", "AssignmentRequested", messageId, new Messages.AssignmentRequested(
                messageId, o.getOrderNo(), o.getAddress().zone(),
                o.getDeliveryWindow().date(), o.getDeliveryWindow().slot(), o.getWeightKg()));
        log.info("assignment.requested orderNo={}", o.getOrderNo());
    }

    public void orderClosed(DeliveryOrder o, Long riderId, String reason) {
        String messageId = UUID.randomUUID().toString();
        enqueue("ld.order.closed", "OrderClosed", messageId,
                new Messages.OrderClosed(messageId, o.getOrderNo(), riderId, reason));
    }

    private void enqueue(String destination, String typeId, String messageId, Object payload) {
        String json;
        try {
            json = mapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
        outbox.save(new OutboxMessage(messageId, destination, typeId, json,
                MDC.get("requestId"), Instant.now()));
    }
}
