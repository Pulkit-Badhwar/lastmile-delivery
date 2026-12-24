package com.quickdrop.delivery.messaging;

import com.quickdrop.delivery.repo.OutboxMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class OutboxDispatchService {
    private final OutboxMessageRepository outbox;
    private final JmsTemplate jms;

    @Transactional
    public void dispatch(String messageId) {
        var event = outbox.findById(messageId).orElse(null);
        if (event == null || event.getPublishedAt() != null) {
            return;
        }

        jms.send(event.getDestination(), session -> {
            var message = session.createTextMessage(event.getPayload());
            message.setStringProperty("_type", event.getTypeId());
            if (event.getRequestId() != null) {
                message.setStringProperty("requestId", event.getRequestId());
            }
            return message;
        });
        event.markPublished(Instant.now());
    }
}
