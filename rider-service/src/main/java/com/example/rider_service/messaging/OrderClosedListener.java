package com.example.rider_service.messaging;

import com.example.rider_service.dto.OrderClosed;
import com.example.rider_service.service.AssignmentService;
import jakarta.jms.JMSException;
import jakarta.jms.Message;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class OrderClosedListener {

    private final InboundMessageHandler inbound;
    private final AssignmentService assignmentService;

    public OrderClosedListener(InboundMessageHandler inbound, AssignmentService assignmentService) {
        this.inbound = inbound;
        this.assignmentService = assignmentService;
    }

    @JmsListener(destination = Queues.ORDER_CLOSED)
    public void onMessage(Message raw) throws JMSException {
        inbound.handle(raw, Queues.ORDER_CLOSED, OrderClosed.class, assignmentService::close);
    }
}
