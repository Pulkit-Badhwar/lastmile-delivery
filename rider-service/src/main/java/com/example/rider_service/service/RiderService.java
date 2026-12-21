package com.example.rider_service.service;

import com.example.rider_service.dto.AssignmentResponse;
import com.example.rider_service.dto.AvailabilityRequest;
import com.example.rider_service.dto.AvailabilityResponse;
import com.example.rider_service.dto.CreateRiderRequest;
import com.example.rider_service.dto.RiderResponse;
import com.example.rider_service.entity.AssignmentStatus;
import com.example.rider_service.entity.Rider;
import com.example.rider_service.entity.RiderAvailability;
import com.example.rider_service.entity.Slot;
import com.example.rider_service.entity.Status;
import com.example.rider_service.repo.AssignmentRepository;
import com.example.rider_service.repo.RiderAvailabilityRepository;
import com.example.rider_service.repo.RiderRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class RiderService {

    private static final Set<String> SORTABLE_FIELDS = Set.of("name", "zone", "id");

    private final RiderRepository riderRepository;
    private final RiderAvailabilityRepository availabilityRepository;
    private final AssignmentRepository assignmentRepository;

    public RiderService(RiderRepository riderRepository,
                        RiderAvailabilityRepository availabilityRepository,
                        AssignmentRepository assignmentRepository) {
        this.riderRepository = riderRepository;
        this.availabilityRepository = availabilityRepository;
        this.assignmentRepository = assignmentRepository;
    }

    @Transactional
    public RiderResponse create(CreateRiderRequest request) {
        if (riderRepository.existsByPhone(request.phone())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A rider with this phone already exists");
        }
        Rider rider = new Rider(request.name(), request.phone(), request.zone(), request.vehicleType());
        if (request.maxActiveOrders() != null) {
            rider.setMaxActiveOrders(request.maxActiveOrders());
        }
        return RiderResponse.from(riderRepository.save(rider));
    }

    public Page<RiderResponse> list(String zone, Status status, Pageable pageable) {
        pageable.getSort().forEach(order -> {
            if (!SORTABLE_FIELDS.contains(order.getProperty())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Cannot sort by '" + order.getProperty() + "'. Allowed: id, name, zone");
            }
        });
        return riderRepository.search(zone, status, pageable).map(RiderResponse::from);
    }

    @Transactional
    public AvailabilityResponse addAvailability(Long riderId, AvailabilityRequest request) {
        Rider rider = findRider(riderId);
        LocalDate date = request.date();

        Set<Slot> slots = EnumSet.noneOf(Slot.class);
        availabilityRepository.findByRiderIdAndDate(riderId, date)
                .forEach(existing -> slots.add(existing.getSlot()));

        for (Slot slot : request.slots()) {
            if (slots.add(slot)) {
                availabilityRepository.save(new RiderAvailability(rider, date, slot));
            }
        }
        return new AvailabilityResponse(riderId, date, slots);
    }

    @Transactional
    public RiderResponse goOffline(Long riderId) {
        Rider rider = findRider(riderId);
        rider.setStatus(Status.OFFLINE);
        return RiderResponse.from(rider);
    }

    public List<AssignmentResponse> assignments(Long riderId, AssignmentStatus status) {
        findRider(riderId);
        return assignmentRepository.findForRider(riderId, status).stream()
                .map(AssignmentResponse::from)
                .toList();
    }

    private Rider findRider(Long riderId) {
        return riderRepository.findById(riderId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Rider " + riderId + " not found"));
    }
}
