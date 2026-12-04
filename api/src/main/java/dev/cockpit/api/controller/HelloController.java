package dev.cockpit.api.controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api")
class HelloController {

    record Hello(String message, Instant serverTime) {}

    @GetMapping("/hello")
    Hello hello() {
        return new Hello("Le cockpit est en ligne", Instant.now());
    }
}