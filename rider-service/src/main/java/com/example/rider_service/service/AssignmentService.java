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

import java.time.Instant;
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
        if (isDuplicate(request.messageId())) {
            return Optional.empty();
        }
        markProcessed(request.messageId());

        Optional<Rider> chosen = RiderSelector.choose(findCandidates(request));
        if (chosen.isEmpty()) {
            log.warn("assignment.no_rider orderNo={}", request.orderNo());
            return Optional.of(result(request.orderNo(), AssignmentOutcome.NO_RIDER, null, null));
        }

        Rider rider = chosen.get();
        // Bumps the rider's @Version so that two concurrent assignments of the same rider conflict.
        entityManager.lock(rider, LockModeType.OPTIMISTIC_FORCE_INCREMENT);

        Instant now = Instant.now();
        assignmentRepository.findByOrderNo(request.orderNo()).ifPresentOrElse(
                existing -> existing.reassign(rider, now),
                () -> assignmentRepository.save(new Assignment(now, rider, request.orderNo())));

        log.info("assignment.made orderNo={} riderId={}", request.orderNo(), rider.getId());
        return Optional.of(result(request.orderNo(), AssignmentOutcome.ASSIGNED, rider.getId(), rider.getName()));
    }

    @Transactional
    public void close(OrderClosed message) {
        if (isDuplicate(message.messageId())) {
            return;
        }
        markProcessed(message.messageId());

        Optional<Assignment> found = assignmentRepository.findByOrderNo(message.orderNo());
        if (found.isEmpty()) {
            log.warn("Order closed for unknown orderNo={}, ignoring", message.orderNo());
            return;
        }
        Assignment assignment = found.get();
        if (assignment.getStatus() == AssignmentStatus.CLOSED) {
            log.warn("Assignment for orderNo={} is already closed, ignoring", message.orderNo());
            return;
        }
        assignment.close(Instant.now());
        log.info("Assignment closed orderNo={} riderId={} reason={}",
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

    private AssignmentResult result(String orderNo, AssignmentOutcome outcome, Long riderId, String riderName) {
        return new AssignmentResult(UUID.randomUUID().toString(), orderNo, outcome, riderId, riderName);
    }
}
