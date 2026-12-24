package com.quickdrop.delivery.messaging;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OutboxMessage {
    @Id
    @Column(length = 36)
    private String messageId;

    @Column(nullable = false, length = 100)
    private String destination;

    @Column(nullable = false, length = 100)
    private String typeId;

    @Column(nullable = false, length = 4000)
    private String payload;

    @Column(length = 255)
    private String requestId;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant publishedAt;

    public OutboxMessage(String messageId, String destination, String typeId, String payload,
                         String requestId, Instant createdAt) {
        this.messageId = messageId;
        this.destination = destination;
        this.typeId = typeId;
        this.payload = payload;
        this.requestId = requestId;
        this.createdAt = createdAt;
    }

    public void markPublished(Instant publishedAt) {
        this.publishedAt = publishedAt;
    }
}
