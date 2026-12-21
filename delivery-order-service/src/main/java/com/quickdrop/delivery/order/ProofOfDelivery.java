package com.quickdrop.delivery.order;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProofOfDelivery {
    @Id private Long orderId;
    @OneToOne(fetch = FetchType.LAZY) @MapsId @JoinColumn(name = "order_id")
    private DeliveryOrder order;
    private String receivedBy;
    private Instant deliveredAt;

    public ProofOfDelivery(DeliveryOrder order, String receivedBy) {
        this.order = order;
        this.receivedBy = receivedBy;
        this.deliveredAt = Instant.now();
    }
}
