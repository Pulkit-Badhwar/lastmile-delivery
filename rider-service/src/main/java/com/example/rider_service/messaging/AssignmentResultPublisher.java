package com.example.rider_service.messaging;

import com.example.rider_service.common.RequestId;
import com.example.rider_service.dto.AssignmentResult;
import org.slf4j.MDC;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Component;

@Component
public class AssignmentResultPublisher {

    private final JmsTemplate jmsTemplate;

    public AssignmentResultPublisher(JmsTemplate jmsTemplate) {
        this.jmsTemplate = jmsTemplate;
    }

    public void publish(AssignmentResult result) {
        String requestId = MDC.get(RequestId.MDC_KEY);
        jmsTemplate.convertAndSend(Queues.ASSIGNMENT_RESULT, result, message -> {
            if (requestId != null) {
                message.setStringProperty(RequestId.JMS_PROPERTY, requestId);
            }
            return message;
        });
    }
}