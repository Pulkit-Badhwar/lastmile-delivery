package com.quickdrop.delivery.messaging;

import com.quickdrop.delivery.service.ResultHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.jms.JMSException;
import jakarta.jms.TextMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ResultListener {
    private final ResultHandler handler;
    private final ObjectMapper mapper;

    @JmsListener(destination = "Id.assignment.result")
    public void onResult(TextMessage message) throws Exception {
        String requestId = message.getStringProperty("requestId");
        if (requestId != null) MDC.put("requestId", requestId);
        try {
            var result = mapper.readValue(message.getText(), Messages.AssignmentResult.class);
            if (result.messageId() == null || result.orderNo() == null || result.outcome() == null)
                throw new IllegalArgumentException("Missing required fields");
            handler.handle(result);
        } catch (Exception e) {
            if (deliveryCount(message) > JmsConfig.MAX_RETRIES)
                log.error("message.failed jmsId={} moving to DLQ", message.getJMSMessageID(), e);
            throw e; // rollback, so the broker redelivers
        } finally {
            MDC.remove("requestId");
        }
    }

    private int deliveryCount(TextMessage m) throws JMSException { return m.getIntProperty("JMSXDeliveryCount"); }
}
