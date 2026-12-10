package dev.cockpit.api.assistant.adapter.in.web;

import dev.cockpit.api.assistant.application.AskService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
class AskController {

    record Question(@NotBlank @Size(max = 300) String question) {}

    private final AskService service;

    AskController(AskService service) {
        this.service = service;
    }

    @PostMapping("/api/ask")
    AskService.Answer ask(@Valid @RequestBody Question body, Principal me) {
        return service.ask(body.question(), me.getName());
    }
}
