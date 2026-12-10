package dev.cockpit.api.activity.adapter.in.web;

import dev.cockpit.api.activity.application.ActivityFeed;
import dev.cockpit.api.activity.domain.ActivityLine;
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
    List<ActivityLine> activity() {
        return feed.latest();
    }
}
