package com.example.rider_service.messaging;

import com.example.rider_service.dto.AssignmentRequested;
import jakarta.jms.TextMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.jms.core.MessageCreator;
import org.springframework.jms.support.converter.MessageConversionException;
import org.springframework.jms.support.converter.MessageConverter;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InboundMessageHandlerTest {

    @Mock
    MessageConverter converter;
    @Mock
    JmsTemplate jmsTemplate;
    @Mock
    TextMessage raw;
    @InjectMocks
    InboundMessageHandler handler;

    @BeforeEach
    void messageThatCannotBeConverted() throws Exception {
        when(raw.getStringProperty("requestId")).thenReturn("req-1");
        when(converter.fromMessage(raw)).thenThrow(new MessageConversionException("invalid json"));
        when(raw.propertyExists("JMSXDeliveryCount")).thenReturn(true);
    }

    @Test
    void failingMessageIsRedeliveredBeforeTheAttemptLimit() throws Exception {
        when(raw.getIntProperty("JMSXDeliveryCount")).thenReturn(3);

        assertThatThrownBy(() -> handler.handle(raw, Queues.ASSIGNMENT_REQUESTED, AssignmentRequested.class, m -> {
        })).isInstanceOf(MessageConversionException.class);

        verify(jmsTemplate, never()).send(any(String.class), any(MessageCreator.class));
    }

    @Test
    void failingMessageGoesToTheDeadLetterQueueOnTheFourthAttempt() throws Exception {
        when(raw.getIntProperty("JMSXDeliveryCount")).thenReturn(4);
        when(raw.getText()).thenReturn("not json");

        handler.handle(raw, Queues.ASSIGNMENT_REQUESTED, AssignmentRequested.class, m -> {
        });

        verify(jmsTemplate).send(eq(Queues.DEAD_LETTER), any(MessageCreator.class));
    }
}
