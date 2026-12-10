package dev.cockpit.api.planning.domain;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ConflictsTest {

    private static Instant at(int hour, int minute) {
        return Instant.parse("2026-12-03T00:00:00Z").plusSeconds(hour * 3600L + minute * 60L);
    }

    private static final Conflicts.Slot HER_CALL = new Conflicts.Slot("elle", "INDISPO", "", at(14, 0), at(15, 0));
    private static final Conflicts.Slot HIS_CALL = new Conflicts.Slot("toi", "INDISPO", "", at(14, 30), at(16, 0));
    private static final Conflicts.Slot HIS_DENTIST = new Conflicts.Slot("toi", "AGENDA", "Dentiste", at(15, 30), at(17, 0));

    @Test
    void deuxIndisponibilitesEnMemeTempsALaMaison() {
        List<Conflicts.Conflict> conflicts = Conflicts.detect(List.of(HER_CALL, HIS_CALL), true);

        assertThat(conflicts).hasSize(1);
        assertThat(conflicts.get(0).rule()).isEqualTo("BUREAU");
        assertThat(conflicts.get(0).start()).isEqualTo(at(14, 30));      // le chevauchement, pas plus
        assertThat(conflicts.get(0).end()).isEqualTo(at(15, 0));
    }

    @Test
    void pasDeConflitDeBureauSiLUnDesDeuxEstAuBureau() {
        assertThat(Conflicts.detect(List.of(HER_CALL, HIS_CALL), false)).isEmpty();
    }

    @Test
    void unRendezVousPendantUneIndisponibilite() {
        List<Conflicts.Conflict> conflicts = Conflicts.detect(List.of(HIS_CALL, HIS_DENTIST), false);

        assertThat(conflicts).extracting(Conflicts.Conflict::rule).containsExactly("AGENDA");
        assertThat(conflicts.get(0).message()).contains("Dentiste");
    }

    @Test
    void desPlagesQuiSeSuiventNeSontPasEnConflit() {
        var after = new Conflicts.Slot("toi", "INDISPO", "", at(15, 0), at(16, 0));
        assertThat(Conflicts.detect(List.of(HER_CALL, after), true)).isEmpty();
    }
}