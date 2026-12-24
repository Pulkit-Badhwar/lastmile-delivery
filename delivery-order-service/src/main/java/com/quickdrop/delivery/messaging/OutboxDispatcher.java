package com.quickdrop.delivery.messaging;

import com.quickdrop.delivery.repo.OutboxMessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "delivery.outbox.dispatch.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxDispatcher {
    private final OutboxMessageRepository outbox;
    private final OutboxDispatchService dispatchService;

    @Scheduled(fixedDelayString = "${delivery.outbox.dispatch.fixed-delay:1000}")
    public void dispatchPending() {
        for (var event : outbox.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc()) {
            try {
                dispatchService.dispatch(event.getMessageId());
            } catch (RuntimeException e) {
                log.error("message.dispatch_failed messageId={} destination={}",
                        event.getMessageId(), event.getDestination(), e);
            }
        }
    }
}
