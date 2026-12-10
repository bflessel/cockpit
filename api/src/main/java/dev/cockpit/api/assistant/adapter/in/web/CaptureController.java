package dev.cockpit.api.assistant.adapter.in.web;

import dev.cockpit.api.assistant.application.CaptureService;
import dev.cockpit.api.assistant.domain.Proposal;
import dev.cockpit.api.planning.application.PlanningCommands;
import dev.cockpit.api.security.CockpitProperties;
import dev.cockpit.api.tasks.application.TaskCommands;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/capture")
class CaptureController {

    record Sentence(@NotBlank @Size(max = 200) String text) {}

    private final CaptureService capture;
    private final TaskCommands tasks;
    private final PlanningCommands planning;
    private final CockpitProperties properties;
    private final Clock clock;

    CaptureController(CaptureService capture, TaskCommands tasks, PlanningCommands planning,
                      CockpitProperties properties, Clock clock) {
        this.capture = capture;
        this.tasks = tasks;
        this.planning = planning;
        this.properties = properties;
        this.clock = clock;
    }

    @PostMapping
    CaptureService.Result propose(@Valid @RequestBody Sentence sentence, Principal me) {
        return capture.propose(sentence.text(), me.getName(), people());
    }

    @PostMapping("/confirm")
    ResponseEntity<List<String>> confirm(@RequestBody Proposal proposalFromUntrustedBrowser, Principal me) {
        Proposal proposal = proposalFromUntrustedBrowser;
        List<String> problems = proposal.problems(LocalDate.now(clock), people());
        if (!problems.isEmpty()) {
            return ResponseEntity.badRequest().body(problems);
        }
        switch (proposal.kind()) {
            case TASK -> tasks.create(proposal.title(), proposal.assignee(), proposal.date(), me.getName());
            case UNAVAILABILITY -> planning.addUnavailability(proposal.assignee(), proposal.date(), proposal.start(), proposal.end());
        }
        return ResponseEntity.accepted().build();
    }

    private Set<String> people() {
        return properties.users().stream().map(CockpitProperties.Person::username).collect(Collectors.toSet());
    }
}
