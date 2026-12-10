package dev.cockpit.api.calendar.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class IcsParserTest {

    private static final String ICS = """
            BEGIN:VCALENDAR
            BEGIN:VEVENT
            UID:a1@google.com
            DTSTART;TZID=Europe/Paris:20261203T180000
            DTEND;TZID=Europe/Paris:20261203T190000
            SUMMARY:Dentiste
            END:VEVENT
            BEGIN:VEVENT
            UID:a2
            DTSTART;VALUE=DATE:20261205
            DTEND;VALUE=DATE:20261206
            SUMMARY:Week-end à Lyon
            END:VEVENT
            BEGIN:VEVENT
            SUMMARY:Sans identifiant, donc ignoré
            DTSTART:20261204T170000Z
            END:VEVENT
            END:VCALENDAR
            """;

    @Test
    void litLesRendezVousEtIgnoreCeuxQuiSontInutilisables() {
        List<IcsParser.Entry> entries = IcsParser.parse(ICS, ZoneId.of("Europe/Paris"));

        assertThat(entries).hasSize(2);
        assertThat(entries.get(0).summary()).isEqualTo("Dentiste");
        assertThat(entries.get(0).start()).isEqualTo(Instant.parse("2026-12-03T17:00:00Z"));   // 18h à Paris
        assertThat(entries.get(1).allDay()).isTrue();
    }
}