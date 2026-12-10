package dev.cockpit.api.tasks.adapter.in.web;

import dev.cockpit.api.tasks.application.TaskCommands;
import dev.cockpit.api.tasks.application.TaskProjection;
import dev.cockpit.api.tasks.domain.Task;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/tasks")
class TaskController {

    record NewTask(@NotBlank @Size(max = 120) String title, String assignee, LocalDate dueDate) {}

    private final TaskCommands commands;
    private final TaskProjection projection;

    TaskController(TaskCommands commands, TaskProjection projection) {
        this.commands = commands;
        this.projection = projection;
    }

    @GetMapping
    List<Task> list() {
        return projection.findAll();
    }

    @PostMapping
    ResponseEntity<Map<String, UUID>> create(@Valid @RequestBody NewTask task, Principal principal) {
        UUID id = commands.create(task.title(), task.assignee(), task.dueDate(), principal.getName());
        return ResponseEntity.accepted().body(Map.of("taskId", id));
    }

    @PostMapping("/{id}/complete")
    ResponseEntity<Void> complete(@PathVariable UUID id, Principal principal) {
        commands.complete(id, principal.getName());
        return ResponseEntity.accepted().build();
    }
}