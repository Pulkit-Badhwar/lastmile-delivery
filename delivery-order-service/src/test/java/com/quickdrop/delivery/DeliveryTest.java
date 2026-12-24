package com.quickdrop.delivery;

import com.quickdrop.delivery.dto.AddressRequest;
import com.quickdrop.delivery.dto.CreateOrderRequest;
import com.quickdrop.delivery.dto.DeliverRequest;
import com.quickdrop.delivery.dto.DeliveryWindowRequest;
import com.quickdrop.delivery.common.Errors;
import com.quickdrop.delivery.messaging.Messages;
import com.quickdrop.delivery.messaging.OutboxMessage;
import com.quickdrop.delivery.repo.ProcessedMessageRepository;
import com.quickdrop.delivery.messaging.Publisher;
import com.quickdrop.delivery.messaging.ProcessedMessage;
import com.quickdrop.delivery.service.OrderService;
import com.quickdrop.delivery.service.ResultHandler;
import com.quickdrop.delivery.repo.OrderRepository;
import com.quickdrop.delivery.repo.OutboxMessageRepository;
import com.quickdrop.delivery.repo.ProofRepository;
import com.quickdrop.delivery.order.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.validation.Validation;
import static com.quickdrop.delivery.order.DeliveryOrder.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DeliveryTest {
    private final LocalDate day = LocalDate.now().plusDays(1);
    private final OrderRepository orders = mock(OrderRepository.class);
    private final ProcessedMessageRepository processed = mock(ProcessedMessageRepository.class);
    private final OutboxMessageRepository outbox = mock(OutboxMessageRepository.class);
    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private final Publisher publisher = new Publisher(outbox, mapper);
    private final ProofRepository proofs = mock(ProofRepository.class);
    private final OrderService service = new OrderService(orders, proofs, publisher);
    private final ResultHandler handler = new ResultHandler(orders, processed);

    private DeliveryOrder order() {
        return new DeliveryOrder(BigDecimal.ONE, new Address("Bob", "9876500002", "5 Marine Dr", "411001", "411"),
                new DeliveryWindow(day, Slot.MORNING), "4821", null);
    }

    private DeliveryOrder outForDelivery() {
        var o = order();
        o.assign(1L, "Ravi");
        o.start();
        return o;
    }

    private Messages.AssignmentResult result(Messages.Outcome outcome) {
        return new Messages.AssignmentResult("m1", "DL-0001", outcome, 7L, "Ravi");
    }

    @Test void happyPath() {
        var o = outForDelivery();
        o.deliver("4821");
        assertEquals(Status.DELIVERED, o.getStatus());
        assertEquals(1, o.getAttempts().size());
    }

    @Test void cannotCancelOnceOut() {
        assertThrows(Errors.Conflict.class, () -> outForDelivery().cancel());
    }

    @Test void nothingAfterFinalStatus() {
        var o = order();
        o.cancel();
        assertThrows(Errors.Conflict.class, () -> o.assign(1L, "Ravi"));
    }

    @Test void wrongOtpChangesNothing() {
        var o = outForDelivery();
        assertThrows(Errors.Conflict.class, () -> o.deliver("0000"));
        assertEquals(Status.OUT_FOR_DELIVERY, o.getStatus());
        assertTrue(o.getAttempts().isEmpty());
    }

    @Test void firstFailureRequeuesForNextDay() {
        var o = outForDelivery();
        o.fail("CUSTOMER_ABSENT");
        assertEquals(Status.CREATED, o.getStatus());
        assertNull(o.getRiderId());
        assertEquals(day.plusDays(1), o.getDeliveryWindow().date());
    }

    @Test void secondFailureIsFinal() {
        var o = outForDelivery();
        o.fail("CUSTOMER_ABSENT");
        o.assign(2L, "Asha");
        o.start();
        o.fail("CUSTOMER_ABSENT");
        assertEquals(Status.FAILED, o.getStatus());
    }

    @Test void assignedResultStoresRider() {
        var o = order();
        when(orders.findByOrderNo("DL-0001")).thenReturn(Optional.of(o));
        handler.handle(result(Messages.Outcome.ASSIGNED));
        assertEquals(7L, o.getRiderId());
        assertEquals(Status.ASSIGNED, o.getStatus());
    }

    @Test void noRiderStaysCreated() {
        var o = order();
        when(orders.findByOrderNo("DL-0001")).thenReturn(Optional.of(o));
        handler.handle(result(Messages.Outcome.NO_RIDER));
        assertEquals(Status.CREATED, o.getStatus());
    }

    @Test void duplicateMessageIgnored() {
        when(processed.existsById("m1")).thenReturn(true);
        handler.handle(result(Messages.Outcome.ASSIGNED));
        verifyNoInteractions(orders);
    }

    @Test void unknownOrderResultIsRecordedAndIgnored() {
        when(orders.findByOrderNo("DL-0001")).thenReturn(Optional.empty());

        handler.handle(result(Messages.Outcome.ASSIGNED));

        verify(processed).save(any(ProcessedMessage.class));
        verify(orders).findByOrderNo("DL-0001");
        verify(orders, never()).save(any(DeliveryOrder.class));
    }

    @Test void createSavesAndEnqueuesAssignmentRequest() throws Exception {
        when(orders.save(any())).thenAnswer(i -> {
            ReflectionTestUtils.setField((DeliveryOrder) i.getArgument(0), "id", 1L);
            return i.getArgument(0);
        });
        var request = new CreateOrderRequest(BigDecimal.ONE,
                new AddressRequest("Bob", "9876500002", "5 Marine Dr", "411001"),
                new DeliveryWindowRequest(day, Slot.MORNING));
        var response = service.create(request, null);
        assertEquals("DL-0001", response.orderNo());
        assertTrue(response.otp().matches("\\d{4}"));
        verify(orders, times(1)).save(any(DeliveryOrder.class));

        var eventCaptor = ArgumentCaptor.forClass(OutboxMessage.class);
        verify(outbox, times(1)).save(eventCaptor.capture());
        var event = eventCaptor.getValue();
        assertEquals("ld.assignment.requested", event.getDestination());
        assertEquals("AssignmentRequested", event.getTypeId());
        assertEquals("DL-0001", mapper.readValue(event.getPayload(),
                Messages.AssignmentRequested.class).orderNo());
    }

    @Test void sameKeyDoesNotRevealOtpOrRepublish() {
        var o = order();
        when(orders.findByIdempotencyKey("k")).thenReturn(Optional.of(o));
        var response = service.create(null, "k");
        assertEquals(o.getOrderNo(), response.orderNo());
        assertNull(response.otp());
        verifyNoInteractions(outbox);
        verify(orders, never()).save(any());
    }

    @Test void deliveryOtpMustBeFourDigits() {
        var factory = Validation.buildDefaultValidatorFactory();
        try {
            var validator = factory.getValidator();
            assertFalse(validator.validate(new DeliverRequest("123", "Bob")).isEmpty());
            assertFalse(validator.validate(new DeliverRequest("12a4", "Bob")).isEmpty());
            assertTrue(validator.validate(new DeliverRequest("4821", "Bob")).isEmpty());
        } finally {
            factory.close();
        }
    }

    @Test void cancelFromAssignedIsAllowedAndClosesAssignment() {
        var o = order();
        o.assign(7L, "Ravi");
        when(orders.findByOrderNo("DL-0001")).thenReturn(Optional.of(o));

        service.cancel("DL-0001");

        assertEquals(Status.CANCELLED, o.getStatus());
        verify(outbox).save(argThat(event -> "ld.order.closed".equals(event.getDestination())));
    }

    @Test void cancelFromCreatedIsAllowedWithoutRider() {
        var o = order();
        when(orders.findByOrderNo("DL-0001")).thenReturn(Optional.of(o));

        service.cancel("DL-0001");

        assertEquals(Status.CANCELLED, o.getStatus());
        verifyNoInteractions(outbox);
    }

    @Test void successfulServiceDeliverySavesProofAndClosesAssignment() {
        var o = outForDelivery();
        when(orders.findByOrderNo("DL-0001")).thenReturn(Optional.of(o));

        service.deliver("DL-0001", new com.quickdrop.delivery.dto.DeliverRequest("4821", "Bob"));

        assertEquals(Status.DELIVERED, o.getStatus());
        verify(proofs).save(any(ProofOfDelivery.class));
        verify(outbox).save(argThat(event -> "ld.order.closed".equals(event.getDestination())));
    }

    @Test void wrongOtpThroughServiceCreatesNoProofOrCloseout() {
        var o = outForDelivery();
        when(orders.findByOrderNo("DL-0001")).thenReturn(Optional.of(o));

        assertThrows(Errors.Conflict.class,
                () -> service.deliver("DL-0001",
                        new com.quickdrop.delivery.dto.DeliverRequest("0000", "Bob")));

        assertTrue(o.getAttempts().isEmpty());
        verify(proofs, never()).save(any(ProofOfDelivery.class));
        verifyNoInteractions(outbox);
    }

    @Test void firstFailureServiceClosesRiderAndRequestsNextDayAssignment() {
        var o = outForDelivery();
        when(orders.findByOrderNo("DL-0001")).thenReturn(Optional.of(o));

        service.fail("DL-0001", new com.quickdrop.delivery.dto.FailRequest("CUSTOMER_ABSENT"));

        assertEquals(Status.CREATED, o.getStatus());
        assertEquals(day.plusDays(1), o.getDeliveryWindow().date());
        verify(outbox, times(2)).save(any(OutboxMessage.class));
        verify(outbox).save(argThat(event -> "ld.order.closed".equals(event.getDestination())));
        verify(outbox).save(argThat(event -> "ld.assignment.requested".equals(event.getDestination())));
    }

    @Test void secondFailureServiceClosesAssignmentWithoutRequeue() {
        var o = outForDelivery();
        o.fail("CUSTOMER_ABSENT");
        o.assign(2L, "Asha");
        o.start();
        when(orders.findByOrderNo("DL-0001")).thenReturn(Optional.of(o));

        service.fail("DL-0001", new com.quickdrop.delivery.dto.FailRequest("CUSTOMER_ABSENT"));

        assertEquals(Status.FAILED, o.getStatus());
        verify(outbox).save(argThat(event -> "ld.order.closed".equals(event.getDestination())));
        verify(outbox, never()).save(argThat(event ->
                "ld.assignment.requested".equals(event.getDestination())));
    }

    @Test void assignmentResultForNonCreatedOrderIsIgnored() {
        var o = outForDelivery();
        when(orders.findByOrderNo("DL-0001")).thenReturn(Optional.of(o));

        handler.handle(result(Messages.Outcome.ASSIGNED));

        assertEquals(Status.OUT_FOR_DELIVERY, o.getStatus());
        assertEquals(1L, o.getRiderId());
    }

    @Test void cannotAssignAfterCancelledStatus() {
        var o = order();
        o.cancel();

        assertThrows(Errors.Conflict.class, () -> o.assign(7L, "Ravi"));
        assertEquals(Status.CANCELLED, o.getStatus());
    }
}
