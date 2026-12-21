package com.example.rider_service.repo;

import com.example.rider_service.entity.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

@Repository
public interface RiderRepository extends JpaRepository<Rider, Long> {

    @Query("""
        select new com.example.rider_service.entity.RiderLoad(
            r,
            (select count(a) from Assignment a
              where a.rider = r
                and a.status = com.example.rider_service.entity.AssignmentStatus.ACTIVE))
        from Rider r
        where r.status = com.example.rider_service.entity.Status.ACTIVE
          and r.zone = :zone
          and r.vehicleType in :vehicleTypes
          and exists (select 1 from RiderAvailability ra
                       where ra.rider = r
                         and ra.date = :date
                         and ra.slot = :slot)
          and (select count(a2) from Assignment a2
                where a2.rider = r
                  and a2.status = com.example.rider_service.entity.AssignmentStatus.ACTIVE)
              < r.maxActiveOrders
        """)
    List<RiderLoad> findQualifying(@Param("zone") String zone,
                                   @Param("date") LocalDate date,
                                   @Param("slot") Slot slot,
                                   @Param("vehicleTypes") Collection<VehicleType> vehicleTypes);


    boolean existsByPhone(String phone);   // duplicate phone gives 409

    @Query("""
    select r from Rider r
    where (:zone is null or r.zone = :zone) and (:status is null or r.status = :status)
    """)
    Page<Rider> search(@Param("zone") String zone, @Param("status") Status status, Pageable pageable);

}