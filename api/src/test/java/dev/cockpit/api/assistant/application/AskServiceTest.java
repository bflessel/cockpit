package dev.cockpit.api.assistant.application;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class AskServiceTest {

    private static final Clock NOW = Clock.fixed(Instant.parse("2026-12-01T09:00:00Z"), ZoneId.of("Europe/Paris"));

    private static AskService serviceWith(ScriptedChatModel modelThatNeverCallsTools) {
        return new AskService(ChatClient.create(modelThatNeverCallsTools), person -> {}, NOW, null, null, null);
    }

    @Test
    void rejectsAnAnswerNotBasedOnAnyData() {
        var model = new ScriptedChatModel("Jeudi, vous avez un dîner chez les Martin à 20h.");

        var answer = serviceWith(model).ask("Qu'est-ce qu'on a jeudi ?", "toi");

        assertThat(model.calls).isEqualTo(1);
        assertThat(answer.found()).isFalse();
        assertThat(answer.sources()).isEmpty();
        assertThat(answer.answer()).doesNotContain("Martin");
    }

    @Test
    void rejectsWhenTheModelItselfSaysItDoesNotKnow() {
        var answer = serviceWith(new ScriptedChatModel(AskService.UNKNOWN)).ask("Quel est le code du portail ?", "toi");

        assertThat(answer.found()).isFalse();
    }

    @Test
    void todaysDateIsSentInThePrompt() {
        var model = new ScriptedChatModel(AskService.UNKNOWN);

        serviceWith(model).ask("On fait quoi demain ?", "toi");

        assertThat(model.lastPrompt).contains("2026-12-01").contains("On fait quoi demain").contains("UNKNOWN");
    }
}
