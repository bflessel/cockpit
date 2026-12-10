package dev.cockpit.api.assistant;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CaptureServiceTest {

    private static final Clock TUESDAY_DEC_1 = Clock.fixed(Instant.parse("2026-12-01T09:00:00Z"), ZoneId.of("Europe/Paris"));
    private static final Set<String> PEOPLE = Set.of("toi", "elle");

    private static CaptureService serviceWith(ScriptedChatModel model) {
        return new CaptureService(ChatClient.create(model), person -> {}, TUESDAY_DEC_1);
    }

    @Test
    void unePhraseClaireDonneUnePropositionSansProbleme() {
        var model = new ScriptedChatModel("""
                {"kind":"TACHE","title":"Dentiste","date":"2026-12-08","start":"18:00","end":null,"assignee":"toi","understood":true}
                """);

        var result = serviceWith(model).propose("dentiste mardi prochain 18h, c'est moi", "toi", PEOPLE);

        assertThat(result.problems()).isEmpty();
        assertThat(result.proposal().title()).isEqualTo("Dentiste");
        assertThat(result.proposal().date()).isEqualTo(LocalDate.of(2026, 12, 8));
        assertThat(model.lastPrompt).contains("dentiste mardi prochain").contains("2026-12-01");
    }

    @Test
    void unePhraseIncomprehensibleNeCreeRien() {
        var model = new ScriptedChatModel("""
                {"kind":null,"title":null,"date":null,"start":null,"end":null,"assignee":null,"understood":false}
                """);

        var result = serviceWith(model).propose("blorp zzz", "toi", PEOPLE);

        assertThat(result.problems()).hasSize(1);
    }

    @Test
    void uneReponseQuiNEstPasDuJsonNeFaitPasPlanter() {
        var result = serviceWith(new ScriptedChatModel("Bien sûr ! Voici votre rendez-vous.")).propose("dentiste", "toi", PEOPLE);

        assertThat(result.proposal()).isNull();
        assertThat(result.problems()).isNotEmpty();
    }

    @Test
    void uneDatePasseeEstRefuseeMemeSiLeModeleLaPropose() {
        var model = new ScriptedChatModel("""
                {"kind":"TACHE","title":"Impôts","date":"2026-11-15","start":null,"end":null,"assignee":"elle","understood":true}
                """);

        var result = serviceWith(model).propose("déclarer les impôts le 15 novembre", "elle", PEOPLE);

        assertThat(result.problems()).containsExactly("La date est dans le passé");
    }
}
