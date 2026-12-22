package com.example.rider_service.service;

import com.example.rider_service.dto.*;
import com.example.rider_service.entity.*;
import com.example.rider_service.repo.AssignmentRepository;
import com.example.rider_service.repo.ProcessedMessageRepository;
import com.example.rider_service.repo.RiderRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class AssignmentService {
    private static final Logger log = LoggerFactory.getLogger(AssignmentService.class);

    private final RiderRepository riderRepository;
    private final AssignmentRepository assignmentRepository;
    private final ProcessedMessageRepository processedMessageRepository;
    private final EntityManager entityManager;

    public AssignmentService(RiderRepository riderRepository,
                             AssignmentRepository assignmentRepository,
                             ProcessedMessageRepository processedMessageRepository,
                             EntityManager entityManager) {
        this.riderRepository = riderRepository;
        this.assignmentRepository = assignmentRepository;
        this.processedMessageRepository = processedMessageRepository;
        this.entityManager = entityManager;
    }

    /**
     * Picks a rider for the order and saves the assignment.
     * Returns the result to publish, or empty when the message was already processed.
     * A concurrent assignment of the same rider surfaces as an optimistic-lock exception at commit.
     */
    @Transactional
    public Optional<AssignmentResult> assign(AssignmentRequested request) {
        Optional<ProcessedMessage> earlier = processedMessageRepository.findById(request.messageId());
        if (earlier.isPresent()) {
            log.warn("message.duplicate messageId={}, re-sending its result", request.messageId());
            // Only an assignment made by this request has the same timestamp.
            Rider rider = assignmentRepository.findByOrderNo(request.orderNo())
                    .filter(a -> a.getAssignedAt().equals(earlier.get().getProcessedAt()))
                    .map(Assignment::getRider)
                    .orElse(null);
            return Optional.of(resultFor(request, rider));
        }

        // One timestamp for both rows, at the precision of datetime(6).
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        processedMessageRepository.save(new ProcessedMessage(request.messageId(), now));

        assignmentRepository.findByOrderNo(request.orderNo())
                .filter(a -> a.getStatus() == AssignmentStatus.ACTIVE)
                .ifPresent(a -> a.close(now));

        Optional<Rider> chosen = RiderSelector.choose(findCandidates(request));
        chosen.ifPresentOrElse(
                rider -> assignTo(rider, request.orderNo(), now),
                () -> log.warn("assignment.no_rider orderNo={}", request.orderNo()));
        return Optional.of(resultFor(request, chosen.orElse(null)));
    }

    private void assignTo(Rider rider, String orderNo, Instant now) {
        entityManager.lock(rider, LockModeType.OPTIMISTIC_FORCE_INCREMENT);

        assignmentRepository.findByOrderNo(orderNo).ifPresentOrElse(
                existing -> existing.reassign(rider, now),
                () -> assignmentRepository.save(new Assignment(now, rider, orderNo)));
        log.info("assignment.made orderNo={} riderId={}", orderNo, rider.getId());
    }

    @Transactional
    public void close(OrderClosed message) {
        if (isDuplicate(message.messageId())) {
            return;
        }
        markProcessed(message.messageId());

        Optional<Assignment> found = assignmentRepository.findForUpdate(message.orderNo());
        if (found.isEmpty()) {
            log.warn("assignment.ignored order closed for unknown orderNo={}", message.orderNo());
            return;
        }
        Assignment assignment = found.get();
        if (assignment.getStatus() == AssignmentStatus.CLOSED) {
            log.warn("assignment.ignored orderNo={}, already closed", message.orderNo());
            return;
        }
        if (!assignment.getRider().getId().equals(message.riderId())) {
            log.warn("assignment.ignored orderNo={}, riderId mismatch",
                    message.orderNo());
            return;
        }
        assignment.close(Instant.now());
        log.info("assignment.closed orderNo={} riderId={} reason={}",
                message.orderNo(), message.riderId(), message.reason());
    }

    private List<RiderLoad> findCandidates(AssignmentRequested request) {
        Set<VehicleType> vehicleTypes = VehicleType.carrying(request.weightKg());
        if (vehicleTypes.isEmpty()) {
            return List.of();
        }
        return riderRepository.findQualifying(
                request.zone(), request.windowDate(), request.slot(), vehicleTypes);
    }

    private boolean isDuplicate(String messageId) {
        if (processedMessageRepository.existsById(messageId)) {
            log.warn("message.duplicate messageId={}", messageId);
            return true;
        }
        return false;
    }

    private void markProcessed(String messageId) {
        processedMessageRepository.save(new ProcessedMessage(messageId, Instant.now()));
    }

    private AssignmentResult resultFor(AssignmentRequested request, Rider rider) {
        String messageId = UUID.nameUUIDFromBytes(
                ("result:" + request.messageId()).getBytes(StandardCharsets.UTF_8)).toString();
        return rider == null
                ? new AssignmentResult(messageId, request.orderNo(), AssignmentOutcome.NO_RIDER, null, null)
                : new AssignmentResult(messageId, request.orderNo(), AssignmentOutcome.ASSIGNED,
                rider.getId(), rider.getName());
    }
}
