package dev.cockpit.api.planning.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SlotsTest {

    private static Instant at(int hour, int minute) {
        return Instant.parse("2026-12-03T00:00:00Z").plusSeconds(hour * 3600L + minute * 60L);
    }

    private static final Slots.Interval EVENING = new Slots.Interval(at(18, 0), at(23, 0));

    @Test
    void uneSoireeVideEstEntierementLibre() {
        assertThat(Slots.free(List.of(), EVENING, Duration.ofHours(2))).containsExactly(EVENING);
    }

    @Test
    void neGardeQueLesTrousAssezLongs() {
        var busy = List.of(new Slots.Interval(at(19, 0), at(20, 0)), new Slots.Interval(at(17, 0), at(18, 15)));

        var free = Slots.free(busy, EVENING, Duration.ofHours(2));

        // 18h15-19h00 est trop court ; il reste 20h00-23h00
        assertThat(free).containsExactly(new Slots.Interval(at(20, 0), at(23, 0)));
    }

    @Test
    void uneSoireePleineNAAucunCreneau() {
        assertThat(Slots.free(List.of(new Slots.Interval(at(17, 0), at(23, 30))), EVENING, Duration.ofHours(1))).isEmpty();
    }
}