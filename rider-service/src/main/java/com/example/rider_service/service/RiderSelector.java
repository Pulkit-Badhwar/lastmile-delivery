package com.example.rider_service.service;

import com.example.rider_service.entity.Rider;
import com.example.rider_service.entity.RiderLoad;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class RiderSelector {

    private static final Comparator<RiderLoad> FEWEST_THEN_LOWEST_ID =
            Comparator.comparingLong((RiderLoad l) -> l.activeCount())
                    .thenComparing(l -> l.rider().getId());

    private RiderSelector() {
    }

    public static Optional<Rider> choose(List<RiderLoad> candidates) {
        return candidates.stream()
                .min(FEWEST_THEN_LOWEST_ID)
                .map(RiderLoad::rider);
    }
}