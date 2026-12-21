package com.quickdrop.delivery.dto;

import com.quickdrop.delivery.order.DeliveryOrder;

public record CreatedOrderResponse(String orderNo, DeliveryOrder.Status status, String otp) {}
