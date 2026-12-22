package com.example.rider_service.messaging;

import com.example.rider_service.common.RequestId;
import jakarta.jms.JMSException;
import jakarta.jms.Message;
import jakarta.jms.TextMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.jms.support.converter.MessageConversionException;
import org.springframework.jms.support.converter.MessageConverter;
import org.springframework.stereotype.Component;

import java.util.function.Consumer;

@Component
public class InboundMessageHandler {

    private static final Logger log = LoggerFactory.getLogger(InboundMessageHandler.class);

    static final int MAX_ATTEMPTS = 4;
    private static final String DELIVERY_COUNT = "JMSXDeliveryCount";

    private final MessageConverter converter;
    private final JmsTemplate jmsTemplate;

    public InboundMessageHandler(MessageConverter converter, JmsTemplate jmsTemplate) {
        this.converter = converter;
        this.jmsTemplate = jmsTemplate;
    }

    public <T> void handle(Message raw, String queue, Class<T> expectedType, Consumer<T> work)
            throws JMSException {
        String requestId = raw.getStringProperty(RequestId.JMS_PROPERTY);
        if (requestId != null) {
            MDC.put(RequestId.MDC_KEY, requestId);
        }
        try {
            process(raw, queue, expectedType, work);
        } finally {
            MDC.remove(RequestId.MDC_KEY);
        }
    }

    private <T> void process(Message raw, String queue, Class<T> expectedType, Consumer<T> work)
            throws JMSException {
        try {
            Object payload = converter.fromMessage(raw);
            if (!expectedType.isInstance(payload)) {
                throw new MessageConversionException("Unexpected message type on " + queue);
            }
            work.accept(expectedType.cast(payload));
        } catch (RuntimeException | JMSException e) {
            int attempt = deliveryCount(raw);
            if (attempt < MAX_ATTEMPTS) {
                log.warn("Processing failed on {} (attempt {} of {}), message will be redelivered: {}",
                        queue, attempt, MAX_ATTEMPTS, e.toString());
                throw e;
            }
            deadLetter(raw, queue);
            log.error("message.failed queue={} attempts={} movedTo={}", queue, attempt, Queues.DEAD_LETTER, e);
        }
    }

    private int deliveryCount(Message raw) throws JMSException {
        return raw.propertyExists(DELIVERY_COUNT) ? raw.getIntProperty(DELIVERY_COUNT) : 1;
    }

    private void deadLetter(Message raw, String queue) throws JMSException {
        String body = raw instanceof TextMessage text ? text.getText() : "";
        String requestId = raw.getStringProperty(RequestId.JMS_PROPERTY);
        jmsTemplate.send(Queues.DEAD_LETTER, session -> {
            TextMessage copy = session.createTextMessage(body);
            copy.setStringProperty("failedQueue", queue);
            if (requestId != null) {
                copy.setStringProperty(RequestId.JMS_PROPERTY, requestId);
            }
            return copy;
        });
    }
}
