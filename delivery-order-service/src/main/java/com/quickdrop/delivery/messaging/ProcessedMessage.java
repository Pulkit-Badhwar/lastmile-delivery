package com.quickdrop.delivery.messaging;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class ProcessedMessage {
    @Id private String messageId;
    private Instant processedAt;
}
