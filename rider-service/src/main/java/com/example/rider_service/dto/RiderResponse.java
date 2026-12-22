package com.example.rider_service.dto;


import com.example.rider_service.entity.Rider;
import com.example.rider_service.entity.Status;
import com.example.rider_service.entity.VehicleType;

public record RiderResponse(
        Long id,
        String name,
        String phone,
        String zone,
        VehicleType vehicleType,
        Status status,
        int maxActiveOrders
) {
    public static RiderResponse from(Rider r) {
        return new RiderResponse(r.getId(), r.getName(), r.getPhone(), r.getZone(),
                r.getVehicleType(), r.getStatus(), r.getMaxActiveOrders());
    }
}