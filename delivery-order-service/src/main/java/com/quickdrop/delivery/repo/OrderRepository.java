package com.quickdrop.delivery.repo;

import com.quickdrop.delivery.order.DeliveryOrder;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<DeliveryOrder, Long> {
    Optional<DeliveryOrder> findByOrderNo(String orderNo);
    Optional<DeliveryOrder> findByIdempotencyKey(String key);

    @Query("""
        select o from DeliveryOrder o
        where (:status is null or o.status = :status)
          and (:zone is null or o.address.zone = :zone)
          and (:date is null or o.deliveryWindow.date = :date)
        """)
    Page<DeliveryOrder> search(@Param("status") DeliveryOrder.Status status, @Param("zone") String zone,
                               @Param("date") LocalDate date, Pageable pageable);
}
