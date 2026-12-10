package dev.cockpit.api.planning.application.port;

import dev.cockpit.api.planning.domain.Conflicts;
import dev.cockpit.api.planning.domain.DayConflict;

import java.time.LocalDate;
import java.util.List;

public interface ConflictStore {

    void replaceConflictsOfDay(LocalDate day, List<Conflicts.Conflict> conflicts);

    List<DayConflict> between(LocalDate from, LocalDate toExclusive);
}
