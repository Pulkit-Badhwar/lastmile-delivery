package com.example.rider_service.repo;

import com.example.rider_service.entity.Assignment;
import com.example.rider_service.entity.AssignmentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AssignmentRepository extends JpaRepository<Assignment, Long> {
    Optional<Assignment> findByOrderNo(String orderNo);

    @Query("""
        select a from Assignment a
        where a.rider.id = :riderId and (:status is null or a.status = :status)
        order by a.assignedAt desc, a.id desc
        """)
    List<Assignment> findForRider(@Param("riderId") Long riderId,
                                  @Param("status") AssignmentStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Assignment a where a.orderNo = :orderNo")
    Optional<Assignment> findForUpdate(@Param("orderNo") String orderNo);
}
