package dev.cockpit.api.security;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;

@RestController
class MeController {

    record Me(String username, List<String> people) {}

    private final CockpitProperties properties;

    MeController(CockpitProperties properties) {
        this.properties = properties;
    }

    @GetMapping("/api/me")
    Me me(Principal principal) {
        return new Me(principal.getName(),
                properties.users().stream().map(CockpitProperties.Person::username).toList());
    }
}