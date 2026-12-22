package com.example.rider_service.service;

import com.example.rider_service.dto.AssignmentOutcome;
import com.example.rider_service.dto.AssignmentRequested;
import com.example.rider_service.dto.AssignmentResult;
import com.example.rider_service.dto.CloseReason;
import com.example.rider_service.dto.OrderClosed;
import com.example.rider_service.entity.Assignment;
import com.example.rider_service.entity.AssignmentStatus;
import com.example.rider_service.entity.ProcessedMessage;
import com.example.rider_service.entity.Rider;
import com.example.rider_service.entity.RiderLoad;
import com.example.rider_service.entity.Slot;
import com.example.rider_service.entity.VehicleType;
import com.example.rider_service.repo.AssignmentRepository;
import com.example.rider_service.repo.ProcessedMessageRepository;
import com.example.rider_service.repo.RiderRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssignmentServiceTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 22);

    @Mock
    RiderRepository riderRepository;
    @Mock
    AssignmentRepository assignmentRepository;
    @Mock
    ProcessedMessageRepository processedMessageRepository;
    @Mock
    EntityManager entityManager;
    @InjectMocks
    AssignmentService service;

    private static Rider rider(long id, String name) {
        Rider rider = new Rider(name, "98765000" + id, "411", VehicleType.SCOOTER);
        rider.setId(id);
        return rider;
    }

    private static AssignmentRequested request(String weightKg) {
        return new AssignmentRequested("m-1", "DL-0001", "411", DATE, Slot.MORNING, new BigDecimal(weightKg));
    }

    private static OrderClosed closeMessage() {
        return new OrderClosed("c-1", "DL-0001", 7L, CloseReason.DELIVERED);
    }

    // ---- assignment requests ----

    @Test
    void assignsTheChosenRiderAndSavesANewAssignment() {
        Rider rider = rider(7, "Asha");
        when(riderRepository.findQualifying(eq("411"), eq(DATE), eq(Slot.MORNING), anyCollection()))
                .thenReturn(List.of(new RiderLoad(rider, 0L)));

        Optional<AssignmentResult> result = service.assign(request("2.0"));

        assertThat(result).isPresent();
        assertThat(result.get().outcome()).isEqualTo(AssignmentOutcome.ASSIGNED);
        assertThat(result.get().riderId()).isEqualTo(7L);
        assertThat(result.get().riderName()).isEqualTo("Asha");

        ArgumentCaptor<Assignment> saved = ArgumentCaptor.forClass(Assignment.class);
        verify(assignmentRepository).save(saved.capture());
        assertThat(saved.getValue().getOrderNo()).isEqualTo("DL-0001");
        assertThat(saved.getValue().getRider()).isSameAs(rider);
        verify(entityManager).lock(rider, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
        verify(processedMessageRepository).save(any(ProcessedMessage.class));
    }

    @Test
    void requeuedOrderReusesItsClosedAssignmentRow() {
        Rider oldRider = rider(1, "Old");
        Rider newRider = rider(2, "New");
        Assignment existing = new Assignment(Instant.EPOCH, oldRider, "DL-0001");
        existing.close(Instant.EPOCH.plusSeconds(60));
        when(assignmentRepository.findByOrderNo("DL-0001")).thenReturn(Optional.of(existing));
        when(riderRepository.findQualifying(any(), any(), any(), any()))
                .thenReturn(List.of(new RiderLoad(newRider, 0L)));

        service.assign(request("2.0"));

        assertThat(existing.getRider()).isSameAs(newRider);
        assertThat(existing.getStatus()).isEqualTo(AssignmentStatus.ACTIVE);
        assertThat(existing.getClosedAt()).isNull();
        verify(assignmentRepository, never()).save(any(Assignment.class));
    }

    @Test
    void nobodyQualifyingGivesNoRiderAndSavesNothing() {
        when(riderRepository.findQualifying(any(), any(), any(), any())).thenReturn(List.of());

        Optional<AssignmentResult> result = service.assign(request("2.0"));

        assertThat(result).isPresent();
        assertThat(result.get().outcome()).isEqualTo(AssignmentOutcome.NO_RIDER);
        assertThat(result.get().riderId()).isNull();
        assertThat(result.get().riderName()).isNull();
        verify(assignmentRepository, never()).save(any(Assignment.class));
        verifyNoInteractions(entityManager);
    }

    @Test
    void parcelTooHeavyForEveryVehicleGivesNoRiderWithoutQuerying() {
        Optional<AssignmentResult> result = service.assign(request("100.01"));

        assertThat(result.orElseThrow().outcome()).isEqualTo(AssignmentOutcome.NO_RIDER);
        verify(riderRepository, never()).findQualifying(any(), any(), any(), any());
    }

    @Test
    void queryIsRestrictedToTheOrdersZoneDateSlotAndVehiclesThatCanCarryIt() {
        when(riderRepository.findQualifying(any(), any(), any(), any())).thenReturn(List.of());

        service.assign(request("10"));

        verify(riderRepository).findQualifying(eq("411"), eq(DATE), eq(Slot.MORNING),
                argThat((Collection<VehicleType> types) -> types.size() == 2
                        && types.contains(VehicleType.SCOOTER)
                        && types.contains(VehicleType.VAN)));
    }

    @Test
    void duplicateRequestReSendsTheRiderWithoutAssigningAgain() {
        Instant then = Instant.EPOCH.plusSeconds(60);
        when(processedMessageRepository.findById("m-1"))
                .thenReturn(Optional.of(new ProcessedMessage("m-1", then)));
        when(assignmentRepository.findByOrderNo("DL-0001"))
                .thenReturn(Optional.of(new Assignment(then, rider(7, "Asha"), "DL-0001")));

        AssignmentResult result = service.assign(request("2.0")).orElseThrow();

        assertThat(result.outcome()).isEqualTo(AssignmentOutcome.ASSIGNED);
        assertThat(result.riderId()).isEqualTo(7L);
        verifyNoInteractions(riderRepository, entityManager);
        verify(assignmentRepository, never()).save(any(Assignment.class));
    }

    @Test
    void duplicateDoesNotReSendAnAssignmentFromAnEarlierRequest() {
        when(processedMessageRepository.findById("m-1"))
                .thenReturn(Optional.of(new ProcessedMessage("m-1", Instant.EPOCH.plusSeconds(60))));
        when(assignmentRepository.findByOrderNo("DL-0001"))
                .thenReturn(Optional.of(new Assignment(Instant.EPOCH, rider(7, "Asha"), "DL-0001")));

        AssignmentResult result = service.assign(request("2.0")).orElseThrow();

        assertThat(result.outcome()).isEqualTo(AssignmentOutcome.NO_RIDER);
    }

    @Test
    void closingFreesTheAssignment() {
        Assignment assignment = new Assignment(Instant.EPOCH, rider(7, "Asha"), "DL-0001");
        when(assignmentRepository.findByOrderNo("DL-0001")).thenReturn(Optional.of(assignment));

        service.close(closeMessage());

        assertThat(assignment.getStatus()).isEqualTo(AssignmentStatus.CLOSED);
        assertThat(assignment.getClosedAt()).isNotNull();
        verify(processedMessageRepository).save(any(ProcessedMessage.class));
    }

    @Test
    void duplicateCloseMessageChangesNothing() {
        when(processedMessageRepository.existsById("c-1")).thenReturn(true);

        service.close(closeMessage());

        verifyNoInteractions(assignmentRepository);
        verify(processedMessageRepository, never()).save(any(ProcessedMessage.class));
    }

    @Test
    void closeForUnknownOrderChangesNothing() {
        when(assignmentRepository.findByOrderNo("DL-0001")).thenReturn(Optional.empty());

        service.close(closeMessage());

        verify(assignmentRepository, never()).save(any(Assignment.class));
    }

    @Test
    void closeForAnAlreadyClosedAssignmentChangesNothing() {
        Assignment assignment = new Assignment(Instant.EPOCH, rider(7, "Asha"), "DL-0001");
        Instant closedEarlier = Instant.EPOCH.plusSeconds(60);
        assignment.close(closedEarlier);
        when(assignmentRepository.findByOrderNo("DL-0001")).thenReturn(Optional.of(assignment));

        service.close(closeMessage());

        assertThat(assignment.getClosedAt()).isEqualTo(closedEarlier);
    }
}
