package com.example.rider_service.repo;

import com.example.rider_service.entity.Assignment;
import com.example.rider_service.entity.Rider;
import com.example.rider_service.entity.RiderAvailability;
import com.example.rider_service.entity.RiderLoad;
import com.example.rider_service.entity.Slot;
import com.example.rider_service.entity.Status;
import com.example.rider_service.entity.VehicleType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The qualification rules live in the JPQL query, so they are proven against the H2 test database
 * (each test rolls back). This is the only place that needs Spring.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RiderRepositoryQueryTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 22);
    private static final Set<VehicleType> ANY_VEHICLE = EnumSet.allOf(VehicleType.class);

    @Autowired
    RiderRepository riderRepository;
    @Autowired
    RiderAvailabilityRepository availabilityRepository;
    @Autowired
    AssignmentRepository assignmentRepository;

    private int phoneSequence = 0;

    private Rider rider(String zone, VehicleType vehicleType) {
        String phone = String.format("98765%05d", ++phoneSequence);
        return riderRepository.save(new Rider("Rider " + phoneSequence, phone, zone, vehicleType));
    }

    private Rider availableRider(String zone, VehicleType vehicleType) {
        Rider rider = rider(zone, vehicleType);
        availabilityRepository.save(new RiderAvailability(rider, DATE, Slot.MORNING));
        return rider;
    }

    private List<RiderLoad> qualifying(String zone, Set<VehicleType> vehicleTypes) {
        return riderRepository.findQualifying(zone, DATE, Slot.MORNING, vehicleTypes);
    }

    @Test
    void qualifyingRiderIsReturnedWithItsActiveCountOnly() {
        Rider rider = availableRider("411", VehicleType.BIKE);
        assignmentRepository.save(new Assignment(Instant.now(), rider, "DL-0001"));
        Assignment closed = assignmentRepository.save(new Assignment(Instant.now(), rider, "DL-0002"));
        closed.close(Instant.now());

        List<RiderLoad> result = qualifying("411", ANY_VEHICLE);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).rider().getId()).isEqualTo(rider.getId());
        assertThat(result.get(0).activeCount()).isEqualTo(1L);
    }

    @Test
    void riderInAnotherZoneIsSkipped() {
        availableRider("411", VehicleType.BIKE);

        assertThat(qualifying("412", ANY_VEHICLE)).isEmpty();
    }

    @Test
    void riderWithoutAvailabilityForTheDateAndSlotIsSkipped() {
        Rider rider = rider("411", VehicleType.BIKE);
        availabilityRepository.save(new RiderAvailability(rider, DATE, Slot.AFTERNOON));
        availabilityRepository.save(new RiderAvailability(rider, DATE.plusDays(1), Slot.MORNING));

        assertThat(qualifying("411", ANY_VEHICLE)).isEmpty();
    }

    @Test
    void riderAtFullCapacityIsSkipped() {
        Rider rider = availableRider("411", VehicleType.BIKE);
        rider.setMaxActiveOrders(1);
        assignmentRepository.save(new Assignment(Instant.now(), rider, "DL-0001"));

        assertThat(qualifying("411", ANY_VEHICLE)).isEmpty();
    }

    @Test
    void closingAnAssignmentFreesOneSlotOfCapacity() {
        Rider rider = availableRider("411", VehicleType.BIKE);
        rider.setMaxActiveOrders(1);
        Assignment assignment = assignmentRepository.save(new Assignment(Instant.now(), rider, "DL-0001"));
        assertThat(qualifying("411", ANY_VEHICLE)).isEmpty();

        assignment.close(Instant.now());

        assertThat(qualifying("411", ANY_VEHICLE)).hasSize(1);
    }

    @Test
    void riderWhoseVehicleCannotCarryTheParcelIsSkipped() {
        availableRider("411", VehicleType.BIKE);

        assertThat(qualifying("411", VehicleType.carrying(new BigDecimal("10")))).isEmpty();
        assertThat(qualifying("411", VehicleType.carrying(new BigDecimal("2")))).hasSize(1);
    }

    @Test
    void offlineRiderIsSkipped() {
        Rider rider = availableRider("411", VehicleType.BIKE);
        rider.setStatus(Status.OFFLINE);

        assertThat(qualifying("411", ANY_VEHICLE)).isEmpty();
    }
}
