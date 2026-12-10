package dev.cockpit.api.assistant;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ProposalTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);
    private static final Set<String> PEOPLE = Set.of("toi", "elle");

    @Test
    void uneTacheCompleteEstAcceptee() {
        var p = new Proposal(Proposal.Kind.TACHE, "Dentiste", LocalDate.of(2026, 12, 8), null, null, "toi", true);
        assertThat(p.problems(TODAY, PEOPLE)).isEmpty();
    }

    @Test
    void cequeLeModeleNAPasComprisEstRefuse() {
        var p = new Proposal(null, null, null, null, null, null, false);
        assertThat(p.problems(TODAY, PEOPLE)).hasSize(1);
    }

    @Test
    void lesReglesSAppliquentQuoiQueDiseLeModele() {
        var p = new Proposal(Proposal.Kind.INDISPONIBILITE, "Appel", LocalDate.of(2026, 11, 8),
                LocalTime.of(15, 0), LocalTime.of(14, 0), "inconnu", true);
        assertThat(p.problems(TODAY, PEOPLE)).hasSize(3);       // date passée, personne inconnue, heures inversées
    }
}