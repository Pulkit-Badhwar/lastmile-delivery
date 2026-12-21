package com.quickdrop.delivery.order;

import com.quickdrop.delivery.common.Errors;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DeliveryOrder {
    public enum Status { CREATED, ASSIGNED, OUT_FOR_DELIVERY, DELIVERED, FAILED, CANCELLED }
    public enum Slot { MORNING, AFTERNOON, EVENING }

    @Embeddable
    public record Address(String name, String phone, String line1, String pincode, String zone) {}

    @Embeddable
    public record DeliveryWindow(@Column(name = "window_date") LocalDate date,
                                 @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR) Slot slot) {}

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String orderNo;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private Status status;
    private BigDecimal weightKg;
    private String otp;
    private Long riderId;
    private String riderName;
    private int attemptCount;
    private String idempotencyKey;
    @Version
    private long version;
    @Embedded private Address address;
    @Embedded private DeliveryWindow deliveryWindow;
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    @OrderBy("attemptNo") @BatchSize(size = 100)
    private List<DeliveryAttempt> attempts = new ArrayList<>();

    public DeliveryOrder(BigDecimal weightKg, Address address, DeliveryWindow window, String otp, String key) {
        this.orderNo = UUID.randomUUID().toString(); // replaced once the id is known
        this.status = Status.CREATED;
        this.weightKg = weightKg;
        this.address = address;
        this.deliveryWindow = window;
        this.otp = otp;
        this.idempotencyKey = key;
    }

    public void numberFromId() { orderNo = "DL-%04d".formatted(id); }

    public void assign(Long riderId, String riderName) {
        require(Status.CREATED);
        this.riderId = riderId;
        this.riderName = riderName;
        status = Status.ASSIGNED;
    }

    public void start() {
        require(Status.ASSIGNED);
        status = Status.OUT_FOR_DELIVERY;
    }

    public void cancel() {
        require(Status.CREATED, Status.ASSIGNED);
        status = Status.CANCELLED;
    }

    public void deliver(String givenOtp) {
        require(Status.OUT_FOR_DELIVERY);
        if (!otp.equals(givenOtp)) throw new Errors.Conflict("Wrong OTP");
        addAttempt(DeliveryAttempt.Outcome.DELIVERED, null);
        status = Status.DELIVERED;
    }

    /** First failure re-queues for the next day; the second is final. */
    public void fail(String reason) {
        require(Status.OUT_FOR_DELIVERY);
        addAttempt(DeliveryAttempt.Outcome.FAILED, reason);
        if (attemptCount >= 2) {
            status = Status.FAILED;
            return;
        }
        status = Status.CREATED;
        riderId = null;
        riderName = null;
        deliveryWindow = new DeliveryWindow(deliveryWindow.date().plusDays(1), deliveryWindow.slot());
    }

    private void addAttempt(DeliveryAttempt.Outcome outcome, String reason) {
        attempts.add(new DeliveryAttempt(this, ++attemptCount, outcome, reason));
    }

    private void require(Status... allowed) {
        if (!Arrays.asList(allowed).contains(status))
            throw new Errors.Conflict("Not allowed when order is " + status);
    }
}
