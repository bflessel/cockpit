package dev.cockpit.api.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties("cockpit")
public record CockpitProperties(List<Person> users, List<Feed> calendars) {

    public record Person(String username, String passwordHash, String displayName) {}

    /** Un agenda à importer : son propriétaire et son lien d'abonnement secret. */
    public record Feed(String owner, String url) {}

    public List<Person> users() {
        return users == null ? List.of() : users;
    }

    public List<Feed> calendars() {
        return calendars == null ? List.of() : calendars;
    }
}