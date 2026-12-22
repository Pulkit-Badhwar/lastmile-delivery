package com.example.rider_service.controller;

import com.example.rider_service.dto.AssignmentResponse;
import com.example.rider_service.dto.AvailabilityRequest;
import com.example.rider_service.dto.AvailabilityResponse;
import com.example.rider_service.dto.CreateRiderRequest;
import com.example.rider_service.dto.RiderResponse;
import com.example.rider_service.entity.AssignmentStatus;
import com.example.rider_service.entity.Status;
import com.example.rider_service.service.RiderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/riders")
@Tag(name = "Riders", description = "Riders, their availability and their assignments")
public class RiderController {

    private static final String PROBLEM_JSON = "application/problem+json";

    private final RiderService riderService;

    public RiderController(RiderService riderService) {
        this.riderService = riderService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a rider")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Rider created"),
            @ApiResponse(responseCode = "400", description = "Validation failed",
                    content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "A rider with this phone already exists",
                    content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    })
    public RiderResponse create(@Valid @RequestBody CreateRiderRequest request) {
        return riderService.create(request);
    }

    @GetMapping
    @Operation(summary = "List riders (paged)",
            description = "Sortable by name, zone or id only.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Page of riders"),
            @ApiResponse(responseCode = "400", description = "Unsupported sort field or invalid parameter",
                    content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    })
    public PagedModel<RiderResponse> list(@RequestParam(required = false) String zone,
                                          @RequestParam(required = false) Status status,
                                          Pageable pageable) {
        return new PagedModel<>(riderService.list(zone, status, pageable));
    }

    @PutMapping("/{id}/availability")
    @Operation(summary = "Add availability slots for a date",
            description = "Existing slots are kept and no duplicates are created.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
            mediaType = "application/json",
            examples = @ExampleObject(name = "Morning and afternoon", value = """
                    { "date": "2026-12-22", "slots": ["MORNING", "AFTERNOON"] }
                    """)))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "All slots the rider now has for that date"),
            @ApiResponse(responseCode = "400", description = "Validation failed",
                    content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Rider not found",
                    content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    })
    public AvailabilityResponse addAvailability(@PathVariable Long id,
                                                @Valid @RequestBody AvailabilityRequest request) {
        return riderService.addAvailability(id, request);
    }

    @PostMapping("/{id}/offline")
    @Operation(summary = "Take a rider offline", description = "An offline rider receives no new assignments.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Rider is now OFFLINE"),
            @ApiResponse(responseCode = "404", description = "Rider not found",
                    content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Rider was modified concurrently",
                    content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    })
    public RiderResponse goOffline(@PathVariable Long id) {
        return riderService.goOffline(id);
    }

    @GetMapping("/{id}/assignments")
    @Operation(summary = "A rider's assignments, newest first")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Assignments"),
            @ApiResponse(responseCode = "400", description = "Invalid status value",
                    content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Rider not found",
                    content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    })
    public List<AssignmentResponse> assignments(@PathVariable Long id,
                                                @RequestParam(required = false) AssignmentStatus status) {
        return riderService.assignments(id, status);
    }
}
