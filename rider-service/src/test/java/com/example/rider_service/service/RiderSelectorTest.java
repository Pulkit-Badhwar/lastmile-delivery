package com.example.rider_service.service;

import com.example.rider_service.entity.Rider;
import com.example.rider_service.entity.RiderLoad;
import com.example.rider_service.entity.VehicleType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RiderSelectorTest {

    private static Rider rider(long id) {
        Rider rider = new Rider("Rider " + id, "98765000" + id, "411", VehicleType.BIKE);
        rider.setId(id);
        return rider;
    }

    @Test
    void riderWithFewestActiveAssignmentsWins() {
        RiderLoad busy = new RiderLoad(rider(1), 2L);
        RiderLoad free = new RiderLoad(rider(2), 0L);

        assertThat(RiderSelector.choose(List.of(busy, free))).contains(free.rider());
    }

    @Test
    void tieGoesToTheLowestRiderId() {
        RiderLoad higherId = new RiderLoad(rider(5), 1L);
        RiderLoad lowerId = new RiderLoad(rider(3), 1L);

        assertThat(RiderSelector.choose(List.of(higherId, lowerId))).contains(lowerId.rider());
    }

    @Test
    void nobodyQualifyingGivesNoChoice() {
        assertThat(RiderSelector.choose(List.of())).isEmpty();
    }
}
