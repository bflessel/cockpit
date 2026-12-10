package dev.cockpit.api.assistant;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.List;

/** Faux modèle : renvoie la réponse dictée, compte ses appels, retient le dernier prompt. */
class ScriptedChatModel implements ChatModel {

    private final String reply;
    int calls = 0;
    String lastPrompt = "";

    ScriptedChatModel(String reply) {
        this.reply = reply;
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        calls++;
        lastPrompt = prompt.getContents();
        return new ChatResponse(List.of(new Generation(new AssistantMessage(reply))));
    }
}
