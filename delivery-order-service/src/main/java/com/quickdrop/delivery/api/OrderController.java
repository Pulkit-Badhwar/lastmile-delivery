package com.quickdrop.delivery.api;

import com.quickdrop.delivery.dto.CreateOrderRequest;
import com.quickdrop.delivery.dto.CreatedOrderResponse;
import com.quickdrop.delivery.dto.DeliverRequest;
import com.quickdrop.delivery.dto.FailRequest;
import com.quickdrop.delivery.dto.OrderResponse;
import com.quickdrop.delivery.dto.PageResponse;
import com.quickdrop.delivery.order.DeliveryOrder;
import com.quickdrop.delivery.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.*;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;

@Tag(name = "Delivery orders")
@ApiResponse(responseCode = "4XX", description = "Error",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {
    private final OrderService service;

    @Operation(summary = "Create an order")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
            content = @Content(mediaType = "application/json", examples = @ExampleObject(
                    name = "Create order",
                    value = """
                            {
                              "weightKg": 2.0,
                              "address": {
                                "name": "Bob",
                                "phone": "9876500002",
                                "line1": "5 Marine Dr",
                                "pincode": "411001"
                              },
                              "window": {
                                "date": "2099-12-22",
                                "slot": "MORNING"
                              }
                            }
                            """)))
    @ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CreatedOrderResponse create(@Valid @RequestBody CreateOrderRequest body,
                   @RequestHeader(name = "Idempotency-Key", required = false) String key,
                   @RequestHeader(name = "X-Request-Id", required = false) String requestId) {
        return service.create(body, key); // requestId is handled by RequestIdFilter
    }

    @Operation(summary = "Get one order with attempts and proof")
    @GetMapping("/{orderNo}")
    OrderResponse get(@PathVariable String orderNo) { return service.get(orderNo); }

    @Operation(summary = "Search orders")
    @GetMapping
    PageResponse<OrderResponse> list(@RequestParam(required = false) DeliveryOrder.Status status,
                             @RequestParam(required = false) String zone,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                             @PageableDefault(sort = "orderNo") Pageable pageable) {
        return service.list(status, zone, date, pageable);
    }

    @Operation(summary = "Cancel an order")
    @PostMapping("/{orderNo}/cancel")
    void cancel(@PathVariable String orderNo) { service.cancel(orderNo); }

    @Operation(summary = "Rider leaves")
    @PostMapping("/{orderNo}/start")
    void start(@PathVariable String orderNo) { service.start(orderNo); }

    @Operation(summary = "Deliver with OTP")
    @PostMapping("/{orderNo}/deliver")
    void deliver(@PathVariable String orderNo, @Valid @RequestBody DeliverRequest body) { service.deliver(orderNo, body); }

    @Operation(summary = "Report a failed attempt")
    @PostMapping("/{orderNo}/fail")
    void fail(@PathVariable String orderNo, @Valid @RequestBody FailRequest body) { service.fail(orderNo, body); }
}
