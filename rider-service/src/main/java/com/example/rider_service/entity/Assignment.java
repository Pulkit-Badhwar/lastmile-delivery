package com.example.rider_service.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
        indexes = {
                @Index(name = "idx_assignment_rider_status",
                        columnList = "rider_id, status")
        }
)
public class Assignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String orderNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rider_id", nullable = false)
    private Rider rider;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AssignmentStatus status = AssignmentStatus.ACTIVE;

    @Column(nullable = false)
    private Instant assignedAt;

    private Instant closedAt;

    public void close(Instant now) {
        this.status = AssignmentStatus.CLOSED;
        this.closedAt = now;
    }

    public void reassign(Rider rider, Instant now) {
        this.rider = rider;
        this.status = AssignmentStatus.ACTIVE;
        this.assignedAt = now;
        this.closedAt = null;
    }

    public Assignment() {
    }

    public Assignment(Instant assignedAt, Rider rider, String orderNo) {
        this.assignedAt = assignedAt;
        this.rider = rider;
        this.orderNo = orderNo;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    public Long getId() {
        return id;
    }

    public Rider getRider() {
        return rider;
    }

    public void setRider(Rider rider) {
        this.rider = rider;
    }

    public AssignmentStatus getStatus() {
        return status;
    }

    public void setStatus(AssignmentStatus status) {
        this.status = status;
    }

    public Instant getAssignedAt() {
        return assignedAt;
    }

    public void setAssignedAt(Instant assignedAt) {
        this.assignedAt = assignedAt;
    }

    public Instant getClosedAt() {
        return closedAt;
    }

    public void setClosedAt(Instant closedAt) {
        this.closedAt = closedAt;
    }
}
