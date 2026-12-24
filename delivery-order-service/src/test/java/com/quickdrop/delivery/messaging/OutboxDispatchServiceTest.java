package com.quickdrop.delivery.messaging;

import com.quickdrop.delivery.repo.OutboxMessageRepository;
import jakarta.jms.Session;
import jakarta.jms.TextMessage;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.Test;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.jms.core.MessageCreator;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
class OutboxDispatchServiceTest {
    private static final String MESSAGE_ID = "e347b9f1-98a5-43ef-9e03-07b0cd28d0c0";

    @Test
    void publishesStoredMessageAndMarksItPublished() throws Exception {
        var repository = mock(OutboxMessageRepository.class);
        var jms = mock(JmsTemplate.class);
        var event = new OutboxMessage(MESSAGE_ID, "ld.assignment.requested",
                "AssignmentRequested", "{\"messageId\":\"" + MESSAGE_ID + "\"}",
                "request-1", Instant.now());
        when(repository.findById(MESSAGE_ID)).thenReturn(Optional.of(event));

        new OutboxDispatchService(repository, jms).dispatch(MESSAGE_ID);

        var creator = ArgumentCaptor.forClass(MessageCreator.class);
        verify(jms).send(eq("ld.assignment.requested"), creator.capture());
        var session = mock(Session.class);
        var message = mock(TextMessage.class);
        when(session.createTextMessage(event.getPayload())).thenReturn(message);
        creator.getValue().createMessage(session);
        verify(message).setStringProperty("_type", "AssignmentRequested");
        verify(message).setStringProperty("requestId", "request-1");
        assertNotNull(event.getPublishedAt());
    }

    @Test
    void failedSendLeavesOutboxMessagePending() {
        var repository = mock(OutboxMessageRepository.class);
        var jms = mock(JmsTemplate.class);
        var event = new OutboxMessage(MESSAGE_ID, "ld.order.closed", "OrderClosed",
                "{}", null, Instant.now());
        when(repository.findById(MESSAGE_ID)).thenReturn(Optional.of(event));
        doThrow(new IllegalStateException("broker unavailable"))
                .when(jms).send(eq("ld.order.closed"), any(MessageCreator.class));

        assertThrows(IllegalStateException.class,
                () -> new OutboxDispatchService(repository, jms).dispatch(MESSAGE_ID));

        assertNull(event.getPublishedAt());
    }
}
