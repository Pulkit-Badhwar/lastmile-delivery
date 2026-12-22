package com.example.rider_service.service;

import com.example.rider_service.dto.AvailabilityRequest;
import com.example.rider_service.dto.AvailabilityResponse;
import com.example.rider_service.entity.Rider;
import com.example.rider_service.entity.RiderAvailability;
import com.example.rider_service.entity.Slot;
import com.example.rider_service.entity.VehicleType;
import com.example.rider_service.repo.AssignmentRepository;
import com.example.rider_service.repo.RiderAvailabilityRepository;
import com.example.rider_service.repo.RiderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RiderServiceTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 22);

    @Mock
    RiderRepository riderRepository;
    @Mock
    RiderAvailabilityRepository availabilityRepository;
    @Mock
    AssignmentRepository assignmentRepository;
    @InjectMocks
    RiderService service;

    private Rider rider;

    @BeforeEach
    void riderWithAMorningSlot() {
        rider = new Rider("Asha", "9876500001", "411", VehicleType.BIKE);
        rider.setId(1L);
        when(riderRepository.findById(1L)).thenReturn(Optional.of(rider));
        when(availabilityRepository.findByRiderIdAndDate(1L, DATE))
                .thenReturn(List.of(new RiderAvailability(rider, DATE, Slot.MORNING)));
    }

    @Test
    void addingTheSameSlotTwiceKeepsOneRow() {
        AvailabilityResponse response =
                service.addAvailability(1L, new AvailabilityRequest(DATE, Set.of(Slot.MORNING)));

        verify(availabilityRepository, never()).save(any(RiderAvailability.class));
        assertThat(response.slots()).containsExactly(Slot.MORNING);
    }

    @Test
    void existingSlotsAreKeptAndOnlyNewOnesAreSaved() {
        AvailabilityResponse response = service.addAvailability(1L,
                new AvailabilityRequest(DATE, Set.of(Slot.MORNING, Slot.AFTERNOON)));

        ArgumentCaptor<RiderAvailability> saved = ArgumentCaptor.forClass(RiderAvailability.class);
        verify(availabilityRepository).save(saved.capture());
        assertThat(saved.getValue().getSlot()).isEqualTo(Slot.AFTERNOON);
        assertThat(response.slots()).containsExactly(Slot.MORNING, Slot.AFTERNOON);
    }
}
