package com.example.rider_service.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.time.Instant;

@Entity
public class ProcessedMessage {

    @Id
    private String messageId;

    private Instant processedAt;

    private Long riderId;

    public Long getRiderId() {
        return riderId;
    }

    public void setRiderId(Long riderId) {
        this.riderId = riderId;
    }

    public ProcessedMessage() {
    }

    public ProcessedMessage(String messageId, Instant processedAt, Long riderId) {
        this.messageId = messageId;
        this.processedAt = processedAt;
        this.riderId = riderId;
    }

    public String getMessageId() {
        return messageId;
    }

    public void setMessageId(String messageId) {
        this.messageId = messageId;
    }

    public Instant getProcessedAt() {
        return processedAt;
    }

    public void setProcessedAt(Instant processedAt) {
        this.processedAt = processedAt;
    }
}
