package dev.cockpit.api.calendar.domain;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public final class IcsParser {

    public record Entry(String uid, String summary, Instant start, Instant end, boolean allDay) {}

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");
    private static final int MAX_PERIODS_FOR_A_RULE_THAT_NEVER_MATCHES = 100_000;
    private static final int DATE_ONLY_LENGTH = 8;
    private static final int DATE_TIME_LENGTH = 15;
    private static final String UNTITLED = "(sans titre)";
    private static final String OCCURRENCE_ID_SEPARATOR = "#";

    private IcsParser() {}

    private record Prop(String params, String value) {}

    private record RawEvent(Map<String, List<Prop>> props) {
        Prop first(String name) {
            List<Prop> values = props.get(name);
            return values == null || values.isEmpty() ? null : values.getFirst();
        }

        List<Prop> all(String name) {
            return props.getOrDefault(name, List.of());
        }

        String text(String name) {
            Prop p = first(name);
            return p == null ? null : p.value();
        }
    }

    private record When(LocalDateTime local, ZoneId zone, boolean dateOnly) {
        Instant instant() {
            return local.atZone(zone).toInstant();
        }
    }

    public static List<Entry> parse(String ics, ZoneId defaultZone, Instant from, Instant to) {
        List<RawEvent> events = readEvents(ics);
        Map<String, List<RawEvent>> modifiedOccurrencesByUid = new HashMap<>();
        List<RawEvent> masters = new ArrayList<>();
        for (RawEvent raw : events) {
            if (isUnusable(raw)) continue;
            if (raw.first("RECURRENCE-ID") != null) {
                modifiedOccurrencesByUid.computeIfAbsent(raw.text("UID"), k -> new ArrayList<>()).add(raw);
            } else {
                masters.add(raw);
            }
        }

        List<Entry> entries = new ArrayList<>();
        for (RawEvent master : masters) {
            if (cancelled(master)) continue;
            String uid = master.text("UID");
            When start = when(master.first("DTSTART"), defaultZone);
            String rrule = master.text("RRULE");
            if (rrule == null) {
                Entry e = entry(uid, master, start, defaultZone);
                if (overlaps(e, from, to)) entries.add(e);
                continue;
            }
            Map<Instant, RawEvent> replacedByOriginalStart = new HashMap<>();
            for (RawEvent o : modifiedOccurrencesByUid.getOrDefault(uid, List.of())) {
                replacedByOriginalStart.put(when(o.first("RECURRENCE-ID"), defaultZone).instant(), o);
            }
            Set<Instant> excluded = excludedDates(master, defaultZone);
            Duration length = length(master, start, defaultZone);
            for (LocalDateTime occurrence : expand(Rule.parse(rrule, start), start, from, to, length)) {
                When at = new When(occurrence, start.zone(), start.dateOnly());
                Instant originalStart = at.instant();
                if (excluded.contains(originalStart)) continue;
                String occurrenceUid = occurrenceUid(uid, originalStart);
                RawEvent replacement = replacedByOriginalStart.get(originalStart);
                Entry e;
                if (replacement != null) {
                    if (cancelled(replacement)) continue;
                    e = entry(occurrenceUid, replacement, when(replacement.first("DTSTART"), defaultZone), defaultZone);
                } else {
                    e = occurrenceEntry(occurrenceUid, master, at, length);
                }
                if (overlaps(e, from, to)) entries.add(e);
            }
            addOccurrencesMovedIntoTheWindowFromOutside(uid, replacedByOriginalStart, entries, defaultZone, from, to);
        }
        entries.sort((a, b) -> a.start().compareTo(b.start()));
        return entries;
    }

    private static boolean isUnusable(RawEvent raw) {
        return raw.text("UID") == null || raw.first("DTSTART") == null;
    }

    private static String occurrenceUid(String uid, Instant originalStart) {
        return uid + OCCURRENCE_ID_SEPARATOR + originalStart;
    }

    private static Set<Instant> excludedDates(RawEvent master, ZoneId defaultZone) {
        Set<Instant> excluded = new HashSet<>();
        for (Prop ex : master.all("EXDATE")) {
            for (String value : ex.value().split(",")) {
                excluded.add(when(new Prop(ex.params(), value), defaultZone).instant());
            }
        }
        return excluded;
    }

    private static void addOccurrencesMovedIntoTheWindowFromOutside(String uid, Map<Instant, RawEvent> replacedByOriginalStart,
                                                                    List<Entry> entries, ZoneId defaultZone,
                                                                    Instant from, Instant to) {
        for (Map.Entry<Instant, RawEvent> o : replacedByOriginalStart.entrySet()) {
            if (cancelled(o.getValue())) continue;
            String occurrenceUid = occurrenceUid(uid, o.getKey());
            if (entries.stream().anyMatch(x -> x.uid().equals(occurrenceUid))) continue;
            Entry e = entry(occurrenceUid, o.getValue(), when(o.getValue().first("DTSTART"), defaultZone), defaultZone);
            if (overlaps(e, from, to)) entries.add(e);
        }
    }

    private static List<RawEvent> readEvents(String ics) {
        List<RawEvent> events = new ArrayList<>();
        Map<String, List<Prop>> current = null;
        int subComponentDepth = 0;
        for (String line : unfold(ics)) {
            String upper = line.toUpperCase();
            if (upper.equals("BEGIN:VEVENT")) {
                current = new LinkedHashMap<>();
                subComponentDepth = 0;
            } else if (upper.equals("END:VEVENT")) {
                if (current != null) events.add(new RawEvent(current));
                current = null;
            } else if (current != null && upper.startsWith("BEGIN:")) {
                subComponentDepth++;
            } else if (current != null && upper.startsWith("END:")) {
                subComponentDepth = Math.max(0, subComponentDepth - 1);
            } else if (current != null && subComponentDepth == 0) {
                int colon = colonOutsideQuotes(line);
                if (colon < 0) continue;
                String head = line.substring(0, colon);
                int semicolon = head.indexOf(';');
                String name = (semicolon < 0 ? head : head.substring(0, semicolon)).toUpperCase();
                String params = semicolon < 0 ? "" : head.substring(semicolon + 1);
                current.computeIfAbsent(name, k -> new ArrayList<>()).add(new Prop(params, line.substring(colon + 1)));
            }
        }
        return events;
    }

    private static int colonOutsideQuotes(String line) {
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') quoted = !quoted;
            else if (c == ':' && !quoted) return i;
        }
        return -1;
    }

    private static List<String> unfold(String ics) {
        List<String> lines = new ArrayList<>();
        for (String raw : ics.split("\\R")) {
            boolean continuesPreviousLine = raw.startsWith(" ") || raw.startsWith("\t");
            if (continuesPreviousLine && !lines.isEmpty()) {
                lines.set(lines.size() - 1, lines.getLast() + raw.substring(1));
            } else if (!raw.isBlank()) {
                lines.add(raw.stripTrailing());
            }
        }
        return lines;
    }

    private static When when(Prop property, ZoneId defaultZone) {
        String value = property.value().trim();
        boolean allDay = value.length() == DATE_ONLY_LENGTH;
        if (allDay) {
            return new When(LocalDate.parse(value, DATE).atStartOfDay(), defaultZone, true);
        }
        boolean utc = value.endsWith("Z");
        if (utc) {
            return new When(LocalDateTime.parse(value.substring(0, DATE_TIME_LENGTH), DATE_TIME), ZoneOffset.UTC, false);
        }
        return new When(LocalDateTime.parse(value.substring(0, DATE_TIME_LENGTH), DATE_TIME),
                zoneFromTzidParameter(property, defaultZone), false);
    }

    private static ZoneId zoneFromTzidParameter(Prop property, ZoneId defaultZone) {
        ZoneId zone = defaultZone;
        for (String param : property.params().split(";")) {
            if (param.toUpperCase().startsWith("TZID=")) {
                String id = param.substring("TZID=".length()).replace("\"", "");
                try { zone = ZoneId.of(id); } catch (Exception unknownZone) { zone = defaultZone; }
            }
        }
        return zone;
    }

    private static Duration length(RawEvent raw, When start, ZoneId defaultZone) {
        Prop end = raw.first("DTEND");
        if (end != null) {
            When e = when(end, defaultZone);
            if (start.dateOnly()) return countInCalendarDaysSinceADayCanLast23Or25Hours(start, e);
            Duration d = Duration.between(start.instant(), e.instant());
            return d.isNegative() ? Duration.ZERO : d;
        }
        String duration = raw.text("DURATION");
        if (duration != null) {
            try {
                return parseDuration(duration.trim());
            } catch (Exception fallBackToDefaultLength) {
                return defaultLength(start);
            }
        }
        return defaultLength(start);
    }

    private static Duration countInCalendarDaysSinceADayCanLast23Or25Hours(When start, When end) {
        return Duration.ofDays(Math.max(1, Duration.between(start.local(), end.local()).toDays()));
    }

    private static Duration defaultLength(When start) {
        return start.dateOnly() ? Duration.ofDays(1) : Duration.ofHours(1);
    }

    static Duration parseDuration(String icalendarDurationIncludingWeeks) {
        String t = icalendarDurationIncludingWeeks.startsWith("+")
                ? icalendarDurationIncludingWeeks.substring(1) : icalendarDurationIncludingWeeks;
        if (t.endsWith("W")) {
            return Duration.ofDays(7L * Long.parseLong(t.substring(1, t.length() - 1)));
        }
        return Duration.parse(t);
    }

    private static Entry entry(String uid, RawEvent raw, When start, ZoneId defaultZone) {
        return occurrenceEntry(uid, raw, start, length(raw, start, defaultZone));
    }

    private static Entry occurrenceEntry(String uid, RawEvent raw, When start, Duration length) {
        String summary = raw.text("SUMMARY") != null ? unescape(raw.text("SUMMARY")) : UNTITLED;
        Instant from = start.instant();
        Instant to = start.dateOnly()
                ? start.local().plusDays(length.toDays()).atZone(start.zone()).toInstant()
                : from.plus(length);
        return new Entry(uid, summary, from, to, start.dateOnly());
    }

    private static boolean cancelled(RawEvent raw) {
        return "CANCELLED".equalsIgnoreCase(raw.text("STATUS"));
    }

    private static boolean overlaps(Entry e, Instant from, Instant to) {
        return !e.end().isBefore(from) && !e.start().isAfter(to);
    }

    private static String unescape(String text) {
        return text.replace("\\n", " ").replace("\\N", " ").replace("\\,", ",").replace("\\;", ";").replace("\\\\", "\\");
    }

    private enum Freq { DAILY, WEEKLY, MONTHLY, YEARLY }

    private record ByDay(int ordinalZeroMeansEveryOne, DayOfWeek day) {}

    private record Rule(Freq freq, int interval, Integer count, Instant until, List<ByDay> byDay,
                        List<Integer> byMonthDay, List<Integer> byMonth, List<Integer> bySetPos, DayOfWeek weekStart) {

        static Rule parse(String text, When start) {
            Map<String, String> parts = new HashMap<>();
            for (String part : text.split(";")) {
                int eq = part.indexOf('=');
                if (eq > 0) parts.put(part.substring(0, eq).toUpperCase(), part.substring(eq + 1).toUpperCase());
            }
            Instant until = null;
            if (parts.containsKey("UNTIL")) {
                String u = parts.get("UNTIL");
                until = u.length() == DATE_ONLY_LENGTH
                        ? LocalDate.parse(u, DATE).plusDays(1).atStartOfDay(start.zone()).toInstant().minusNanos(1)
                        : when(new Prop("", u), start.zone()).instant();
            }
            List<ByDay> byDay = new ArrayList<>();
            if (parts.containsKey("BYDAY")) {
                for (String d : parts.get("BYDAY").split(",")) {
                    String code = d.substring(d.length() - 2);
                    String ord = d.substring(0, d.length() - 2);
                    byDay.add(new ByDay(ord.isEmpty() || ord.equals("+") ? 0 : Integer.parseInt(ord.replace("+", "")), day(code)));
                }
            }
            return new Rule(supportedFrequencyOrNullForFirstOccurrenceOnly(parts.getOrDefault("FREQ", "")),
                    Integer.parseInt(parts.getOrDefault("INTERVAL", "1")),
                    parts.containsKey("COUNT") ? Integer.valueOf(parts.get("COUNT")) : null,
                    until, byDay, ints(parts.get("BYMONTHDAY")), ints(parts.get("BYMONTH")), ints(parts.get("BYSETPOS")),
                    parts.containsKey("WKST") ? day(parts.get("WKST")) : DayOfWeek.MONDAY);
        }

        private static Freq supportedFrequencyOrNullForFirstOccurrenceOnly(String freq) {
            try {
                return Freq.valueOf(freq);
            } catch (IllegalArgumentException unsupported) {
                return null;
            }
        }

        private static List<Integer> ints(String csv) {
            List<Integer> values = new ArrayList<>();
            if (csv != null) for (String v : csv.split(",")) values.add(Integer.parseInt(v.replace("+", "")));
            return values;
        }

        private static DayOfWeek day(String code) {
            return switch (code) {
                case "MO" -> DayOfWeek.MONDAY;
                case "TU" -> DayOfWeek.TUESDAY;
                case "WE" -> DayOfWeek.WEDNESDAY;
                case "TH" -> DayOfWeek.THURSDAY;
                case "FR" -> DayOfWeek.FRIDAY;
                case "SA" -> DayOfWeek.SATURDAY;
                case "SU" -> DayOfWeek.SUNDAY;
                default -> throw new IllegalArgumentException("Unknown day: " + code);
            };
        }
    }

    private static List<LocalDateTime> expand(Rule rule, When start, Instant from, Instant to, Duration length) {
        List<LocalDateTime> result = new ArrayList<>();
        if (rule.freq() == null) {
            result.add(start.local());
            return result;
        }
        LocalDate first = start.local().toLocalDate();
        LocalTime time = start.local().toLocalTime();
        int emittedSinceFirstStartBecauseCountIncludesPastOccurrences = 0;
        for (int period = 0; period < MAX_PERIODS_FOR_A_RULE_THAT_NEVER_MATCHES; period++) {
            for (LocalDate date : candidates(rule, first, period)) {
                boolean beforeRuleStarts = date.isBefore(first);
                if (beforeRuleStarts) continue;
                LocalDateTime local = date.atTime(time);
                Instant at = local.atZone(start.zone()).toInstant();
                if (rule.until() != null && at.isAfter(rule.until())) return result;
                if (rule.count() != null && emittedSinceFirstStartBecauseCountIncludesPastOccurrences >= rule.count()) return result;
                emittedSinceFirstStartBecauseCountIncludesPastOccurrences++;
                if (at.isAfter(to)) return result;
                if (!at.plus(length).isBefore(from)) result.add(local);
            }
        }
        return result;
    }

    private static List<LocalDate> candidates(Rule rule, LocalDate first, int period) {
        long step = (long) period * rule.interval();
        TreeSet<LocalDate> dates = new TreeSet<>();
        switch (rule.freq()) {
            case DAILY -> {
                LocalDate d = first.plusDays(step);
                if (matchesFilters(rule, d)) dates.add(d);
            }
            case WEEKLY -> {
                LocalDate weekStart = first.with(TemporalAdjusters.previousOrSame(rule.weekStart())).plusWeeks(step);
                List<DayOfWeek> days = rule.byDay().isEmpty() ? List.of(first.getDayOfWeek())
                        : rule.byDay().stream().map(ByDay::day).toList();
                for (int i = 0; i < 7; i++) {
                    LocalDate d = weekStart.plusDays(i);
                    if (days.contains(d.getDayOfWeek()) && (rule.byMonth().isEmpty() || rule.byMonth().contains(d.getMonthValue()))) {
                        dates.add(d);
                    }
                }
            }
            case MONTHLY -> {
                LocalDate month = first.withDayOfMonth(1).plusMonths(step);
                if (rule.byMonth().isEmpty() || rule.byMonth().contains(month.getMonthValue())) {
                    dates.addAll(inMonth(rule, month, first));
                }
            }
            case YEARLY -> {
                int year = first.getYear() + (int) step;
                List<Integer> months = rule.byMonth().isEmpty() ? List.of(first.getMonthValue()) : rule.byMonth();
                for (int m : months) {
                    dates.addAll(inMonth(rule, LocalDate.of(year, m, 1), first));
                }
            }
        }
        return bySetPos(rule, new ArrayList<>(dates));
    }

    private static Set<LocalDate> inMonth(Rule rule, LocalDate month, LocalDate first) {
        Set<LocalDate> days = new TreeSet<>();
        int length = month.lengthOfMonth();
        if (rule.byDay().isEmpty() && rule.byMonthDay().isEmpty()) {
            boolean dayExistsThisMonthOtherwiseSkippedPerRfc5545 = first.getDayOfMonth() <= length;
            if (dayExistsThisMonthOtherwiseSkippedPerRfc5545) days.add(month.withDayOfMonth(first.getDayOfMonth()));
            return days;
        }
        Set<LocalDate> byMonthDay = new TreeSet<>();
        for (int n : rule.byMonthDay()) {
            int day = n > 0 ? n : length + n + 1;
            if (day >= 1 && day <= length) byMonthDay.add(month.withDayOfMonth(day));
        }
        Set<LocalDate> byDay = new TreeSet<>();
        for (ByDay bd : rule.byDay()) {
            List<LocalDate> all = new ArrayList<>();
            for (LocalDate d = month.with(TemporalAdjusters.firstInMonth(bd.day())); d.getMonth() == month.getMonth(); d = d.plusWeeks(1)) {
                all.add(d);
            }
            if (bd.ordinalZeroMeansEveryOne() == 0) byDay.addAll(all);
            else {
                int index = bd.ordinalZeroMeansEveryOne() > 0 ? bd.ordinalZeroMeansEveryOne() - 1 : all.size() + bd.ordinalZeroMeansEveryOne();
                if (index >= 0 && index < all.size()) byDay.add(all.get(index));
            }
        }
        if (rule.byDay().isEmpty()) return byMonthDay;
        if (rule.byMonthDay().isEmpty()) return byDay;
        Set<LocalDate> matchingBothLikeFridayThe13th = byDay;
        matchingBothLikeFridayThe13th.retainAll(byMonthDay);
        return matchingBothLikeFridayThe13th;
    }

    private static boolean matchesFilters(Rule rule, LocalDate d) {
        if (!rule.byMonth().isEmpty() && !rule.byMonth().contains(d.getMonthValue())) return false;
        if (!rule.byMonthDay().isEmpty()) {
            int length = d.lengthOfMonth();
            boolean ok = rule.byMonthDay().stream().anyMatch(n -> (n > 0 ? n : length + n + 1) == d.getDayOfMonth());
            if (!ok) return false;
        }
        return rule.byDay().isEmpty() || rule.byDay().stream().anyMatch(b -> b.day() == d.getDayOfWeek());
    }

    private static List<LocalDate> bySetPos(Rule rule, List<LocalDate> dates) {
        if (rule.bySetPos().isEmpty() || dates.isEmpty()) return dates;
        TreeSet<LocalDate> kept = new TreeSet<>();
        for (int pos : rule.bySetPos()) {
            int index = pos > 0 ? pos - 1 : dates.size() + pos;
            if (index >= 0 && index < dates.size()) kept.add(dates.get(index));
        }
        return new ArrayList<>(kept);
    }
}
