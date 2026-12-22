package com.quickdrop.delivery.messaging;

import com.quickdrop.delivery.order.DeliveryOrder;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Component;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class Publisher {
    private final JmsTemplate jms;
    private final ObjectMapper mapper;

    public void assignmentRequested(DeliveryOrder o) {
        send("ld.assignment.requested", "AssignmentRequested", new Messages.AssignmentRequested(
                UUID.randomUUID().toString(), o.getOrderNo(), o.getAddress().zone(),
                o.getDeliveryWindow().date(), o.getDeliveryWindow().slot(), o.getWeightKg()));
        log.info("assignment.requested orderNo={}", o.getOrderNo());
    }

    public void orderClosed(DeliveryOrder o, Long riderId, String reason) {
        send("ld.order.closed", "OrderClosed",
                new Messages.OrderClosed(UUID.randomUUID().toString(), o.getOrderNo(), riderId, reason));
    }

    private void send(String queue, String type, Object payload) {
        String json;
        try {
            json = mapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
        String requestId = MDC.get("requestId");
        jms.send(queue, session -> {
            var message = session.createTextMessage(json);
            message.setStringProperty("_type", type);
            message.setStringProperty("requestId", requestId);
            return message;
        });
    }
}
