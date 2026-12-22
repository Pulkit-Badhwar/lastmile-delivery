package com.example.rider_service.messaging;

import com.example.rider_service.dto.AssignmentRequested;
import com.example.rider_service.dto.AssignmentResult;
import com.example.rider_service.service.AssignmentService;
import jakarta.jms.JMSException;
import jakarta.jms.Message;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class AssignmentRequestListener {

    private static final Logger log = LoggerFactory.getLogger(AssignmentRequestListener.class);

    private final InboundMessageHandler inbound;
    private final AssignmentService assignmentService;
    private final AssignmentResultPublisher publisher;

    public AssignmentRequestListener(InboundMessageHandler inbound,
                                     AssignmentService assignmentService,
                                     AssignmentResultPublisher publisher) {
        this.inbound = inbound;
        this.assignmentService = assignmentService;
        this.publisher = publisher;
    }

    @JmsListener(destination = Queues.ASSIGNMENT_REQUESTED)
    public void onMessage(Message raw) throws JMSException {
        inbound.handle(raw, Queues.ASSIGNMENT_REQUESTED, AssignmentRequested.class, this::process);
    }

    private void process(AssignmentRequested request) {
        log.info("assignment.requested orderNo={} zone={} date={} slot={}",
                request.orderNo(), request.zone(), request.windowDate(), request.slot());
        assignWithOneRetry(request).ifPresent(publisher::publish);
    }

    private Optional<AssignmentResult> assignWithOneRetry(AssignmentRequested request) {
        try {
            return assignmentService.assign(request);
        } catch (ConcurrencyFailureException e) {
            log.warn("Concurrency conflict for orderNo={}, running the selection once more",
                    request.orderNo());
            return assignmentService.assign(request);
        }
    }
}