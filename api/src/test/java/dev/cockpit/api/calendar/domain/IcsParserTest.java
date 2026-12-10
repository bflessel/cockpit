package dev.cockpit.api.calendar.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class IcsParserTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");
    private static final Instant FROM = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant TO = Instant.parse("2027-12-31T00:00:00Z");

    private static List<IcsParser.Entry> parse(String events) {
        return parse(events, FROM, TO);
    }

    private static List<IcsParser.Entry> parse(String events, Instant from, Instant to) {
        return IcsParser.parse("BEGIN:VCALENDAR\n" + events.strip() + "\nEND:VCALENDAR\n", PARIS, from, to);
    }

    private static List<LocalDate> days(List<IcsParser.Entry> entries) {
        return entries.stream().map(e -> e.start().atZone(PARIS).toLocalDate()).toList();
    }

    @Test
    void litLesRendezVousEtIgnoreCeuxQuiSontInutilisables() {
        var entries = parse("""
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
                """);

        assertThat(entries).hasSize(2);
        assertThat(entries.get(0).uid()).isEqualTo("a1@google.com");           // non récurrent : l'UID tel quel
        assertThat(entries.get(0).summary()).isEqualTo("Dentiste");
        assertThat(entries.get(0).start()).isEqualTo(Instant.parse("2026-12-03T17:00:00Z"));   // 18h à Paris
        assertThat(entries.get(1).allDay()).isTrue();
    }

    @Test
    void ignoreCeQuiEstHorsDeLaFenetre() {
        var entries = parse("""
                BEGIN:VEVENT
                UID:vieux
                DTSTART:20250101T100000Z
                SUMMARY:Il y a longtemps
                END:VEVENT
                """);

        assertThat(entries).isEmpty();
    }

    @Test
    void unRendezVousHebdomadaireCommenceIlYALongtempsApparaitChaqueSemaine() {
        // Le cas qui faisait disparaître le sport : la première occurrence est en 2025, hors de la fenêtre.
        var entries = parse("""
                BEGIN:VEVENT
                UID:sport
                DTSTART;TZID=Europe/Paris:20250107T190000
                DTEND;TZID=Europe/Paris:20250107T203000
                RRULE:FREQ=WEEKLY;BYDAY=TU
                SUMMARY:Sport
                END:VEVENT
                """, Instant.parse("2026-12-01T00:00:00Z"), Instant.parse("2026-12-22T00:00:00Z"));

        assertThat(days(entries)).containsExactly(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 8), LocalDate.of(2026, 12, 15));
        assertThat(entries).allSatisfy(e -> {
            assertThat(e.summary()).isEqualTo("Sport");
            assertThat(e.end()).isEqualTo(e.start().plusSeconds(90 * 60));
        });
        assertThat(entries.get(0).uid()).isEqualTo("sport#" + entries.get(0).start());
    }

    @Test
    void gardeLHeureLocaleAuChangementDHeure() {
        var entries = parse("""
                BEGIN:VEVENT
                UID:cours
                DTSTART;TZID=Europe/Paris:20270322T180000
                DTEND;TZID=Europe/Paris:20270322T190000
                RRULE:FREQ=WEEKLY;COUNT=2
                SUMMARY:Cours
                END:VEVENT
                """);

        assertThat(entries).extracting(e -> e.start().atZone(PARIS).toLocalTime())
                .containsExactly(LocalTime.of(18, 0), LocalTime.of(18, 0));         // avant et après le 28 mars
        assertThat(entries.get(0).start()).isEqualTo(Instant.parse("2027-03-22T17:00:00Z"));
        assertThat(entries.get(1).start()).isEqualTo(Instant.parse("2027-03-29T16:00:00Z"));
    }

    @Test
    void plusieursJoursParSemaineUnIntervalleEtUneDateDeFin() {
        var entries = parse("""
                BEGIN:VEVENT
                UID:garde
                DTSTART;TZID=Europe/Paris:20261207T080000
                DTEND;TZID=Europe/Paris:20261207T090000
                RRULE:FREQ=WEEKLY;INTERVAL=2;BYDAY=MO,TH;UNTIL=20261231T225959Z
                SUMMARY:Garde
                END:VEVENT
                """);

        assertThat(days(entries)).containsExactly(
                LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 10),
                LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 24));
    }

    @Test
    void lesDatesExcluesEtLesOccurrencesDeplaceesOuAnnulees() {
        var entries = parse("""
                BEGIN:VEVENT
                UID:yoga
                DTSTART;TZID=Europe/Paris:20261202T120000
                DTEND;TZID=Europe/Paris:20261202T130000
                RRULE:FREQ=WEEKLY;COUNT=4
                EXDATE;TZID=Europe/Paris:20261209T120000
                SUMMARY:Yoga
                END:VEVENT
                BEGIN:VEVENT
                UID:yoga
                RECURRENCE-ID;TZID=Europe/Paris:20261216T120000
                DTSTART;TZID=Europe/Paris:20261217T180000
                DTEND;TZID=Europe/Paris:20261217T190000
                SUMMARY:Yoga (décalé)
                END:VEVENT
                BEGIN:VEVENT
                UID:yoga
                RECURRENCE-ID;TZID=Europe/Paris:20261223T120000
                DTSTART;TZID=Europe/Paris:20261223T120000
                STATUS:CANCELLED
                SUMMARY:Yoga
                END:VEVENT
                """);

        assertThat(entries).extracting(IcsParser.Entry::summary).containsExactly("Yoga", "Yoga (décalé)");
        assertThat(days(entries)).containsExactly(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 17));
        // L'occurrence déplacée garde l'identifiant de celle qu'elle remplace : la projection la met à jour.
        assertThat(entries.get(1).uid()).isEqualTo("yoga#" + Instant.parse("2026-12-16T11:00:00Z"));
    }

    @Test
    void mensuelParRangDuJourEtParQuantieme() {
        var secondThursday = parse("""
                BEGIN:VEVENT
                UID:club
                DTSTART;TZID=Europe/Paris:20261210T200000
                RRULE:FREQ=MONTHLY;BYDAY=2TH;COUNT=3
                SUMMARY:Club de lecture
                END:VEVENT
                """);
        assertThat(days(secondThursday)).containsExactly(
                LocalDate.of(2026, 12, 10), LocalDate.of(2027, 1, 14), LocalDate.of(2027, 2, 11));

        var lastFriday = parse("""
                BEGIN:VEVENT
                UID:pot
                DTSTART;TZID=Europe/Paris:20261225T180000
                RRULE:FREQ=MONTHLY;BYDAY=-1FR;COUNT=2
                SUMMARY:Pot
                END:VEVENT
                """);
        assertThat(days(lastFriday)).containsExactly(LocalDate.of(2026, 12, 25), LocalDate.of(2027, 1, 29));

        var the31st = parse("""
                BEGIN:VEVENT
                UID:loyer
                DTSTART;VALUE=DATE:20261231
                RRULE:FREQ=MONTHLY;COUNT=3
                SUMMARY:Loyer
                END:VEVENT
                """);
        // Pas de 31 février ni de 31 avril : ces mois-là sont sautés.
        assertThat(days(the31st)).containsExactly(
                LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 31), LocalDate.of(2027, 3, 31));
    }

    @Test
    void dernierJourOuvreDuMoisAvecBySetPos() {
        var entries = parse("""
                BEGIN:VEVENT
                UID:compta
                DTSTART;TZID=Europe/Paris:20261231T090000
                RRULE:FREQ=MONTHLY;BYDAY=MO,TU,WE,TH,FR;BYSETPOS=-1;COUNT=2
                SUMMARY:Compta
                END:VEVENT
                """);

        assertThat(days(entries)).containsExactly(LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 29));
    }

    @Test
    void unAnniversaireRevientChaqueAnnee() {
        var entries = parse("""
                BEGIN:VEVENT
                UID:anniv
                DTSTART;VALUE=DATE:19900315
                DTEND;VALUE=DATE:19900316
                RRULE:FREQ=YEARLY
                SUMMARY:Anniversaire de Léa
                END:VEVENT
                """);

        assertThat(entries).singleElement().satisfies(e -> {
            assertThat(e.allDay()).isTrue();
            assertThat(e.start().atZone(PARIS).toLocalDate()).isEqualTo(LocalDate.of(2027, 3, 15));
            assertThat(e.end().atZone(PARIS).toLocalDate()).isEqualTo(LocalDate.of(2027, 3, 16));
        });
    }

    @Test
    void lesAlarmesNeRemplacentPasLesProprietesDuRendezVousEtDateTimeNEstPasUneJourneeEntiere() {
        var entries = parse("""
                BEGIN:VEVENT
                DTSTART;VALUE=DATE-TIME:20261203T180000
                DURATION:PT2H
                BEGIN:VALARM
                UID:alarme-apple
                ACTION:DISPLAY
                DESCRIPTION:Rappel
                END:VALARM
                UID:vrai-uid
                SUMMARY:Théâtre
                END:VEVENT
                """);

        assertThat(entries).singleElement().satisfies(e -> {
            assertThat(e.uid()).isEqualTo("vrai-uid");
            assertThat(e.allDay()).isFalse();
            assertThat(e.end()).isEqualTo(e.start().plusSeconds(2 * 3600));
        });
    }

    @Test
    void unRendezVousAnnuleNApparaitPas() {
        var entries = parse("""
                BEGIN:VEVENT
                UID:annule
                DTSTART:20261204T170000Z
                STATUS:CANCELLED
                SUMMARY:Annulé
                END:VEVENT
                """);

        assertThat(entries).isEmpty();
    }

    @Test
    void lesDureesEnSemaines() {
        assertThat(IcsParser.parseDuration("P1W")).hasDays(7);
        assertThat(IcsParser.parseDuration("PT1H30M")).hasMinutes(90);
    }
}
