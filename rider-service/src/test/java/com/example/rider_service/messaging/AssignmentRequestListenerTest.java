package com.example.rider_service.messaging;

import com.example.rider_service.dto.AssignmentOutcome;
import com.example.rider_service.dto.AssignmentRequested;
import com.example.rider_service.dto.AssignmentResult;
import com.example.rider_service.entity.Slot;
import com.example.rider_service.service.AssignmentService;
import jakarta.jms.JMSException;
import jakarta.jms.Message;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.OptimisticLockingFailureException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssignmentRequestListenerTest {

    private final AssignmentRequested request = new AssignmentRequested(
            "m-1", "DL-0001", "411", LocalDate.of(2026, 12, 22), Slot.MORNING, new BigDecimal("2.0"));
    private final AssignmentResult result =
            new AssignmentResult("r-1", "DL-0001", AssignmentOutcome.ASSIGNED, 7L, "Asha");

    @Mock
    InboundMessageHandler inbound;
    @Mock
    AssignmentService assignmentService;
    @Mock
    AssignmentResultPublisher publisher;
    @Mock
    Message raw;
    @InjectMocks
    AssignmentRequestListener listener;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void runTheWorkStraightAway() throws JMSException {
        doAnswer(invocation -> {
            ((Consumer<AssignmentRequested>) invocation.getArgument(3)).accept(request);
            return null;
        }).when(inbound).handle(any(), any(), any(), any());
    }

    @Test
    void conflictOnTheRiderRunsTheSelectionOnceMore() throws Exception {
        when(assignmentService.assign(request))
                .thenThrow(new OptimisticLockingFailureException("conflict"))
                .thenReturn(Optional.of(result));

        listener.onMessage(raw);

        verify(assignmentService, times(2)).assign(request);
        verify(publisher).publish(result);
    }

    @Test
    void secondConflictIsNotSwallowed() {
        when(assignmentService.assign(request)).thenThrow(new OptimisticLockingFailureException("conflict"));

        assertThatThrownBy(() -> listener.onMessage(raw)).isInstanceOf(OptimisticLockingFailureException.class);

        verify(assignmentService, times(2)).assign(request);
        verifyNoInteractions(publisher);
    }

    @Test
    void deadlockAlsoRunsTheSelectionOnceMore() throws Exception {
        when(assignmentService.assign(request))
                .thenThrow(new CannotAcquireLockException("deadlock"))
                .thenReturn(Optional.of(result));

        listener.onMessage(raw);

        verify(assignmentService, times(2)).assign(request);
        verify(publisher).publish(result);
    }
}
