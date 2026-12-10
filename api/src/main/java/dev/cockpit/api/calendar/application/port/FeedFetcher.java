package dev.cockpit.api.calendar.application.port;

public interface FeedFetcher {

    String fetch(String url) throws Exception;
}
