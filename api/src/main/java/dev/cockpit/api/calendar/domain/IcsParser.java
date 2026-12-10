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

/**
 * Lit le format iCalendar (.ics) et renvoie les rendez-vous qui touchent une fenêtre de temps.
 * <p>
 * Ce qu'il gère : événements datés, journées entières, fuseaux horaires, lignes repliées, DTEND ou DURATION,
 * événements récurrents (RRULE : DAILY, WEEKLY, MONTHLY, YEARLY avec INTERVAL, COUNT, UNTIL, BYDAY,
 * BYMONTHDAY, BYMONTH, BYSETPOS, WKST), dates exclues (EXDATE), occurrences modifiées (RECURRENCE-ID),
 * événements annulés (STATUS:CANCELLED), sous-composants ignorés (VALARM).
 * <p>
 * Ce qu'il ne gère pas : RDATE, les règles à la minute ou à l'heure (FREQ=HOURLY…), BYWEEKNO, BYYEARDAY.
 * <p>
 * Chaque occurrence d'un événement récurrent reçoit son propre identifiant : {@code UID#début-d'origine}.
 * Une occurrence modifiée garde celui de l'occurrence qu'elle remplace.
 */
public final class IcsParser {

    public record Entry(String uid, String summary, Instant start, Instant end, boolean allDay) {}

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");
    private static final int MAX_PERIODS = 100_000;            // garde-fou : une règle qui ne produit jamais rien

    private IcsParser() {}

    /** Une propriété : ses paramètres (TZID=…, VALUE=DATE) et sa valeur. */
    private record Prop(String params, String value) {}

    /** Un VEVENT brut : chaque nom de propriété peut apparaître plusieurs fois (EXDATE). */
    private record Raw(Map<String, List<Prop>> props) {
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

    /** Une date de début ou de fin lue dans le fichier, avec son fuseau. */
    private record When(LocalDateTime local, ZoneId zone, boolean dateOnly) {
        Instant instant() {
            return local.atZone(zone).toInstant();
        }
    }

    public static List<Entry> parse(String ics, ZoneId defaultZone, Instant from, Instant to) {
        List<Raw> events = readEvents(ics);
        Map<String, List<Raw>> overridesByUid = new HashMap<>();
        List<Raw> masters = new ArrayList<>();
        for (Raw raw : events) {
            if (raw.text("UID") == null || raw.first("DTSTART") == null) continue;    // inutilisable : ignoré
            if (raw.first("RECURRENCE-ID") != null) {
                overridesByUid.computeIfAbsent(raw.text("UID"), k -> new ArrayList<>()).add(raw);
            } else {
                masters.add(raw);
            }
        }

        List<Entry> entries = new ArrayList<>();
        for (Raw master : masters) {
            if (cancelled(master)) continue;
            String uid = master.text("UID");
            When start = when(master.first("DTSTART"), defaultZone);
            String rrule = master.text("RRULE");
            if (rrule == null) {
                Entry e = entry(uid, master, start, defaultZone);
                if (overlaps(e, from, to)) entries.add(e);
                continue;
            }
            // Occurrences remplacées (déplacées ou annulées), repérées par leur début d'origine.
            Map<Instant, Raw> overrides = new HashMap<>();
            for (Raw o : overridesByUid.getOrDefault(uid, List.of())) {
                overrides.put(when(o.first("RECURRENCE-ID"), defaultZone).instant(), o);
            }
            Set<Instant> excluded = new HashSet<>();
            for (Prop ex : master.all("EXDATE")) {
                for (String value : ex.value().split(",")) {
                    excluded.add(when(new Prop(ex.params(), value), defaultZone).instant());
                }
            }
            Duration length = length(master, start, defaultZone);
            for (LocalDateTime occurrence : expand(Rule.parse(rrule, start), start, from, to, length)) {
                When at = new When(occurrence, start.zone(), start.dateOnly());
                Instant original = at.instant();
                if (excluded.contains(original)) continue;
                String occurrenceUid = uid + "#" + original;
                Raw override = overrides.get(original);
                Entry e;
                if (override != null) {
                    if (cancelled(override)) continue;
                    e = entry(occurrenceUid, override, when(override.first("DTSTART"), defaultZone), defaultZone);
                } else {
                    e = occurrenceEntry(occurrenceUid, master, at, length);
                }
                if (overlaps(e, from, to)) entries.add(e);
            }
            // Une occurrence déplacée depuis l'extérieur de la fenêtre peut y entrer.
            for (Map.Entry<Instant, Raw> o : overrides.entrySet()) {
                if (cancelled(o.getValue())) continue;
                String occurrenceUid = uid + "#" + o.getKey();
                if (entries.stream().anyMatch(x -> x.uid().equals(occurrenceUid))) continue;
                Entry e = entry(occurrenceUid, o.getValue(), when(o.getValue().first("DTSTART"), defaultZone), defaultZone);
                if (overlaps(e, from, to)) entries.add(e);
            }
        }
        entries.sort((a, b) -> a.start().compareTo(b.start()));
        return entries;
    }

    // ---------- lecture du fichier ----------

    private static List<Raw> readEvents(String ics) {
        List<Raw> events = new ArrayList<>();
        Map<String, List<Prop>> current = null;
        int nested = 0;                                       // profondeur dans un sous-composant (VALARM…)
        for (String line : unfold(ics)) {
            String upper = line.toUpperCase();
            if (upper.equals("BEGIN:VEVENT")) {
                current = new LinkedHashMap<>();
                nested = 0;
            } else if (upper.equals("END:VEVENT")) {
                if (current != null) events.add(new Raw(current));
                current = null;
            } else if (current != null && upper.startsWith("BEGIN:")) {
                nested++;
            } else if (current != null && upper.startsWith("END:")) {
                nested = Math.max(0, nested - 1);
            } else if (current != null && nested == 0) {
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

    /** Le premier « : » qui n'est pas dans un paramètre entre guillemets (TZID="America/New_York"…). */
    private static int colonOutsideQuotes(String line) {
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') quoted = !quoted;
            else if (c == ':' && !quoted) return i;
        }
        return -1;
    }

    /** Une ligne longue est coupée, et sa suite commence par un espace : on recolle. */
    private static List<String> unfold(String ics) {
        List<String> lines = new ArrayList<>();
        for (String raw : ics.split("\\R")) {
            if ((raw.startsWith(" ") || raw.startsWith("\t")) && !lines.isEmpty()) {
                lines.set(lines.size() - 1, lines.getLast() + raw.substring(1));
            } else if (!raw.isBlank()) {
                lines.add(raw.stripTrailing());
            }
        }
        return lines;
    }

    // ---------- dates ----------

    private static When when(Prop property, ZoneId defaultZone) {
        String value = property.value().trim();
        if (value.length() == 8) {                            // 20261203 : journée entière
            return new When(LocalDate.parse(value, DATE).atStartOfDay(), defaultZone, true);
        }
        if (value.endsWith("Z")) {                            // 20261203T170000Z : heure UTC
            return new When(LocalDateTime.parse(value.substring(0, 15), DATE_TIME), ZoneOffset.UTC, false);
        }
        ZoneId zone = defaultZone;                            // DTSTART;TZID=Europe/Paris:20261203T180000
        for (String param : property.params().split(";")) {
            if (param.toUpperCase().startsWith("TZID=")) {
                String id = param.substring(5).replace("\"", "");
                try { zone = ZoneId.of(id); } catch (Exception ignored) { zone = defaultZone; }
            }
        }
        return new When(LocalDateTime.parse(value.substring(0, 15), DATE_TIME), zone, false);
    }

    /** La durée d'un événement : DTEND, sinon DURATION, sinon une journée ou une heure. */
    private static Duration length(Raw raw, When start, ZoneId defaultZone) {
        Prop end = raw.first("DTEND");
        if (end != null) {
            When e = when(end, defaultZone);
            // Pour une journée entière, on compte en jours de calendrier (un jour peut faire 23 h ou 25 h).
            if (start.dateOnly()) return Duration.ofDays(Math.max(1, Duration.between(start.local(), e.local()).toDays()));
            Duration d = Duration.between(start.instant(), e.instant());
            return d.isNegative() ? Duration.ZERO : d;
        }
        String duration = raw.text("DURATION");
        if (duration != null) {
            try {
                return parseDuration(duration.trim());
            } catch (Exception ignored) {
                // on retombe sur la durée par défaut
            }
        }
        return start.dateOnly() ? Duration.ofDays(1) : Duration.ofHours(1);
    }

    /** P1W, P2D, PT1H30M, P1DT2H : la forme iCalendar, que Duration.parse ne lit pas en entier (semaines). */
    static Duration parseDuration(String text) {
        String t = text.startsWith("+") ? text.substring(1) : text;
        if (t.endsWith("W")) {
            return Duration.ofDays(7L * Long.parseLong(t.substring(1, t.length() - 1)));
        }
        return Duration.parse(t);
    }

    private static Entry entry(String uid, Raw raw, When start, ZoneId defaultZone) {
        return occurrenceEntry(uid, raw, start, length(raw, start, defaultZone));
    }

    private static Entry occurrenceEntry(String uid, Raw raw, When start, Duration length) {
        String summary = raw.text("SUMMARY") != null ? unescape(raw.text("SUMMARY")) : "(sans titre)";
        Instant from = start.instant();
        Instant to = start.dateOnly()
                ? start.local().plusDays(length.toDays()).atZone(start.zone()).toInstant()
                : from.plus(length);
        return new Entry(uid, summary, from, to, start.dateOnly());
    }

    private static boolean cancelled(Raw raw) {
        return "CANCELLED".equalsIgnoreCase(raw.text("STATUS"));
    }

    private static boolean overlaps(Entry e, Instant from, Instant to) {
        return !e.end().isBefore(from) && !e.start().isAfter(to);
    }

    private static String unescape(String text) {
        return text.replace("\\n", " ").replace("\\N", " ").replace("\\,", ",").replace("\\;", ";").replace("\\\\", "\\");
    }

    // ---------- récurrence ----------

    private enum Freq { DAILY, WEEKLY, MONTHLY, YEARLY }

    /** BYDAY=2TH : le deuxième jeudi. ordinal 0 : tous les jeudis de la période. */
    private record ByDay(int ordinal, DayOfWeek day) {}

    private record Rule(Freq freq, int interval, Integer count, Instant until, List<ByDay> byDay,
                        List<Integer> byMonthDay, List<Integer> byMonth, List<Integer> bySetPos, DayOfWeek weekStart) {

        static Rule parse(String text, When start) {
            Map<String, String> parts = new HashMap<>();
            for (String part : text.split(";")) {
                int eq = part.indexOf('=');
                if (eq > 0) parts.put(part.substring(0, eq).toUpperCase(), part.substring(eq + 1).toUpperCase());
            }
            Freq freq;
            try {
                freq = Freq.valueOf(parts.getOrDefault("FREQ", ""));
            } catch (IllegalArgumentException e) {
                freq = null;                                  // fréquence non gérée : seule la première occurrence compte
            }
            Instant until = null;
            if (parts.containsKey("UNTIL")) {
                String u = parts.get("UNTIL");
                until = u.length() == 8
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
            return new Rule(freq,
                    Integer.parseInt(parts.getOrDefault("INTERVAL", "1")),
                    parts.containsKey("COUNT") ? Integer.valueOf(parts.get("COUNT")) : null,
                    until, byDay, ints(parts.get("BYMONTHDAY")), ints(parts.get("BYMONTH")), ints(parts.get("BYSETPOS")),
                    parts.containsKey("WKST") ? day(parts.get("WKST")) : DayOfWeek.MONDAY);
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
                default -> throw new IllegalArgumentException("Jour inconnu : " + code);
            };
        }
    }

    /**
     * Les débuts (heure locale) des occurrences qui peuvent toucher [from, to]. Les occurrences d'avant la fenêtre
     * sont quand même parcourues : COUNT se compte depuis le tout premier début.
     */
    private static List<LocalDateTime> expand(Rule rule, When start, Instant from, Instant to, Duration length) {
        List<LocalDateTime> result = new ArrayList<>();
        if (rule.freq() == null) {
            result.add(start.local());
            return result;
        }
        LocalDate first = start.local().toLocalDate();
        LocalTime time = start.local().toLocalTime();
        int emitted = 0;
        for (int period = 0; period < MAX_PERIODS; period++) {
            for (LocalDate date : candidates(rule, first, period)) {
                if (date.isBefore(first)) continue;            // la règle ne commence qu'au premier début
                LocalDateTime local = date.atTime(time);
                Instant at = local.atZone(start.zone()).toInstant();
                if (rule.until() != null && at.isAfter(rule.until())) return result;
                if (rule.count() != null && emitted >= rule.count()) return result;
                emitted++;
                if (at.isAfter(to)) return result;
                if (!at.plus(length).isBefore(from)) result.add(local);
            }
        }
        return result;
    }

    /** Les dates candidates de la n-ième période (jour, semaine, mois ou année) après celle du premier début. */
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

    /** Les jours retenus dans un mois : par BYDAY, par BYMONTHDAY, ou le même quantième que le premier début. */
    private static Set<LocalDate> inMonth(Rule rule, LocalDate month, LocalDate first) {
        Set<LocalDate> days = new TreeSet<>();
        int length = month.lengthOfMonth();
        if (rule.byDay().isEmpty() && rule.byMonthDay().isEmpty()) {
            // Le 31 n'existe pas tous les mois, le 29 février pas toutes les années : on saute (RFC 5545).
            if (first.getDayOfMonth() <= length) days.add(month.withDayOfMonth(first.getDayOfMonth()));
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
            if (bd.ordinal() == 0) byDay.addAll(all);
            else {
                int index = bd.ordinal() > 0 ? bd.ordinal() - 1 : all.size() + bd.ordinal();
                if (index >= 0 && index < all.size()) byDay.add(all.get(index));
            }
        }
        if (rule.byDay().isEmpty()) return byMonthDay;
        if (rule.byMonthDay().isEmpty()) return byDay;
        byDay.retainAll(byMonthDay);                          // les deux : le vendredi 13
        return byDay;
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

    /** BYSETPOS=-1 : la dernière des dates candidates de la période (par exemple le dernier jour ouvré du mois). */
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
