package com.example.rider_service.repo;

import com.example.rider_service.entity.Assignment;
import com.example.rider_service.entity.Rider;
import com.example.rider_service.entity.RiderAvailability;
import com.example.rider_service.entity.RiderLoad;
import com.example.rider_service.entity.Slot;
import com.example.rider_service.entity.Status;
import com.example.rider_service.entity.VehicleType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;

import com.example.rider_service.entity.ProcessedMessage;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("integration")
class RiderRepositoryQueryTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 22);
    private static final Set<VehicleType> ANY_VEHICLE = EnumSet.allOf(VehicleType.class);

    private static EntityManagerFactory factory;

    private EntityManager entityManager;
    private RiderRepository riderRepository;
    private RiderAvailabilityRepository availabilityRepository;
    private AssignmentRepository assignmentRepository;

    private int phoneSequence = 0;

    @BeforeAll
    static void createSchema() {
        factory = new PersistenceConfiguration("query-test")
                .managedClass(Rider.class)
                .managedClass(RiderAvailability.class)
                .managedClass(Assignment.class)
                .managedClass(ProcessedMessage.class)
                .property(PersistenceConfiguration.JDBC_URL,
                        "jdbc:h2:mem:queryTest;MODE=MySQL;DB_CLOSE_DELAY=-1;"
                                + "INIT=RUNSCRIPT FROM 'classpath:schema.sql'")
                .property(PersistenceConfiguration.JDBC_USER, "sa")
                .property(PersistenceConfiguration.JDBC_PASSWORD, "")
                .property("hibernate.physical_naming_strategy",
                        "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy")
                .property("hibernate.hbm2ddl.auto", "validate")
                .createEntityManagerFactory();
    }

    @AfterAll
    static void closeFactory() {
        if (factory != null) {
            factory.close();
        }
    }

    @BeforeEach
    void beginTransaction() {
        entityManager = factory.createEntityManager();
        entityManager.getTransaction().begin();

        JpaRepositoryFactory repositories = new JpaRepositoryFactory(entityManager);
        riderRepository = repositories.getRepository(RiderRepository.class);
        availabilityRepository = repositories.getRepository(RiderAvailabilityRepository.class);
        assignmentRepository = repositories.getRepository(AssignmentRepository.class);
    }

    @AfterEach
    void rollBack() {
        entityManager.getTransaction().rollback();
        entityManager.close();
    }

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
