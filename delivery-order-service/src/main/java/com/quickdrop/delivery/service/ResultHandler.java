package com.quickdrop.delivery.service;

import com.quickdrop.delivery.messaging.Messages;
import com.quickdrop.delivery.messaging.ProcessedMessage;
import com.quickdrop.delivery.order.DeliveryOrder;
import com.quickdrop.delivery.repo.OrderRepository;
import com.quickdrop.delivery.repo.ProcessedMessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResultHandler {
    private final OrderRepository orders;
    private final ProcessedMessageRepository processed;

    @Transactional
    public void handle(Messages.AssignmentResult r) {
        if (processed.existsById(r.messageId())) {
            log.warn("message.duplicate messageId={}", r.messageId());
            return;
        }
        processed.save(new ProcessedMessage(r.messageId(), Instant.now()));
        var order = orders.findByOrderNo(r.orderNo()).orElse(null);
        if (order == null || order.getStatus() != DeliveryOrder.Status.CREATED) {
            log.warn("assignment.ignored orderNo={}", r.orderNo());
        } else if (r.outcome() == Messages.Outcome.NO_RIDER) {
            log.warn("assignment.no_rider orderNo={}", r.orderNo());
        } else {
            order.assign(r.riderId(), r.riderName());
            log.info("assignment.made orderNo={} riderId={}", r.orderNo(), r.riderId());
        }
    }
}
