package com.quickdrop.delivery.order;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;

@Entity
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DeliveryAttempt {
    public enum Outcome { DELIVERED, FAILED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "order_id")
    private DeliveryOrder order;
    private int attemptNo;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    private Outcome outcome;
    private String reason;
    @Column(name = "attempted_at")
    private Instant at;

    DeliveryAttempt(DeliveryOrder order, int attemptNo, Outcome outcome, String reason) {
        this.order = order;
        this.attemptNo = attemptNo;
        this.outcome = outcome;
        this.reason = reason;
        this.at = Instant.now();
    }
}
