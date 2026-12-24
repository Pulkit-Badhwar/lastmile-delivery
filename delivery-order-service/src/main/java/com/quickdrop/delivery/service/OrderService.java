package com.quickdrop.delivery.service;

import com.quickdrop.delivery.dto.CreateOrderRequest;
import com.quickdrop.delivery.dto.CreatedOrderResponse;
import com.quickdrop.delivery.dto.DeliverRequest;
import com.quickdrop.delivery.dto.FailRequest;
import com.quickdrop.delivery.dto.OrderResponse;
import com.quickdrop.delivery.dto.PageResponse;
import com.quickdrop.delivery.common.Errors;
import com.quickdrop.delivery.messaging.Publisher;
import com.quickdrop.delivery.order.DeliveryOrder;
import com.quickdrop.delivery.order.ProofOfDelivery;
import com.quickdrop.delivery.repo.OrderRepository;
import com.quickdrop.delivery.repo.ProofRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.Set;

@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class OrderService {
    private static final Set<String> SORTS = Set.of("orderNo", "weightKg", "windowDate");
    private final OrderRepository orders;
    private final ProofRepository proofs;
    private final Publisher publisher;
    private final SecureRandom random = new SecureRandom();

    public CreatedOrderResponse create(CreateOrderRequest r, String key) {
        if (key != null) {
            var existing = orders.findByIdempotencyKey(key);
            if (existing.isPresent()) {
                var order = existing.get();
                return new CreatedOrderResponse(order.getOrderNo(), order.getStatus(), null);
            }
        }
        var a = r.address();
        var order = new DeliveryOrder(r.weightKg(),
                new DeliveryOrder.Address(a.name(), a.phone(), a.line1(), a.pincode(), a.pincode().substring(0, 3)),
                new DeliveryOrder.DeliveryWindow(r.window().date(), r.window().slot()),
                "%04d".formatted(random.nextInt(10_000)), key);
        orders.save(order);
        order.numberFromId();
        log.info("order.created orderNo={} phone=******{}", order.getOrderNo(), a.phone().substring(6));
        publisher.assignmentRequested(order);
        return created(order);
    }

    @Transactional(readOnly = true)
    public OrderResponse get(String orderNo) {
        var o = find(orderNo);
        return OrderResponse.from(o, proofs.findById(o.getId()).orElse(null));
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> list(DeliveryOrder.Status status, String zone, LocalDate date, Pageable p) {
        Sort sort = Sort.by(p.getSort().stream().map(s -> {
            if (!SORTS.contains(s.getProperty())) throw new Errors.BadRequest("Cannot sort by " + s.getProperty());
            return s.getProperty().equals("windowDate") ? s.withProperty("deliveryWindow.date") : s;
        }).toList());
        var page = orders.search(status, zone, date, PageRequest.of(p.getPageNumber(), p.getPageSize(), sort));
        // proof is only returned by the single-order endpoint, which avoids a query per row
        return new PageResponse<>(page.map(o -> OrderResponse.from(o, null)).getContent(),
                page.getNumber(), page.getSize(), page.getTotalElements());
    }

    public void cancel(String orderNo) {
        var o = find(orderNo);
        o.cancel();
        if (o.getRiderId() != null) publisher.orderClosed(o, o.getRiderId(), "CANCELLED");
    }

    public void start(String orderNo) { find(orderNo).start(); }

    public void deliver(String orderNo, DeliverRequest r) {
        var o = find(orderNo);
        try {
            o.deliver(r.otp());
        } catch (Errors.Conflict e) {
            log.warn("delivery.rejected orderNo={} cause={}", orderNo, e.getMessage());
            throw e;
        }
        proofs.save(new ProofOfDelivery(o, r.receivedBy()));
        publisher.orderClosed(o, o.getRiderId(), "DELIVERED");
        log.info("delivery.completed orderNo={}", orderNo);
    }

    public void fail(String orderNo, FailRequest r) {
        var o = find(orderNo);
        Long riderId = o.getRiderId(); // fail() may clear it
        o.fail(r.reason());
        publisher.orderClosed(o, riderId, "FAILED");
        if (o.getStatus() == DeliveryOrder.Status.CREATED) publisher.assignmentRequested(o);
        log.info("delivery.failed orderNo={} attempt={}", orderNo, o.getAttemptCount());
    }

    private DeliveryOrder find(String orderNo) {
        return orders.findByOrderNo(orderNo)
                .orElseThrow(() -> new Errors.NotFound("Order " + orderNo + " not found"));
    }

    private CreatedOrderResponse created(DeliveryOrder o) {
        return new CreatedOrderResponse(o.getOrderNo(), o.getStatus(), o.getOtp());
    }
}
