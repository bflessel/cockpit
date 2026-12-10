package dev.cockpit.api.activity.adapter.in.web;

import dev.cockpit.api.activity.adapter.in.kafka.ActivityFeed;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
class ActivityController {

    private final ActivityFeed feed;

    ActivityController(ActivityFeed feed) {
        this.feed = feed;
    }

    @GetMapping("/api/activity")
    List<ActivityFeed.Line> activity() {
        return feed.latest();
    }
}