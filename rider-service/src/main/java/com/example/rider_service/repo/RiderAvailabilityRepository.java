package com.example.rider_service.repo;

import com.example.rider_service.entity.RiderAvailability;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface RiderAvailabilityRepository extends JpaRepository<RiderAvailability, Long> {
    List<RiderAvailability> findByRiderIdAndDate(Long riderId, LocalDate date);
}