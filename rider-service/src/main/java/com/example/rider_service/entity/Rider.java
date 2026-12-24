package com.example.rider_service.entity;

import jakarta.persistence.*;

@Entity
public class Rider {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private Long version;

    @Column(nullable = false)
    private String name;

    @Column(length = 10, unique = true, nullable = false)
    private String phone;

    @Column(length = 3, nullable = false)
    private String zone;

    @Column(nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private VehicleType vehicleType;

    @Column(nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private Status status = Status.ACTIVE;

    @Column(nullable = false)
    private int maxActiveOrders = 3;

    public void setId(Long id) {
        this.id = id;
    }

    public Rider() {
    }

    public Rider(String name, String phone, String zone, VehicleType vehicleType) {
        this.name = name;
        this.phone = phone;
        this.zone = zone;
        this.vehicleType = vehicleType;
    }

    public Long getId() {
        return id;
    }

    public Long getVersion() {
        return version;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getZone() {
        return zone;
    }

    public void setZone(String zone) {
        this.zone = zone;
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public void setVehicleType(VehicleType vehicleType) {
        this.vehicleType = vehicleType;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public int getMaxActiveOrders() {
        return maxActiveOrders;
    }

    public void setMaxActiveOrders(int maxActiveOrders) {
        this.maxActiveOrders = maxActiveOrders;
    }
}
