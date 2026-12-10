package dev.cockpit.api.calendar.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lit le format iCalendar (.ics) : juste ce qu'il faut pour des agendas simples.
 * Ce qu'il gère : événements datés, journées entières, fuseaux horaires, lignes repliées.
 * Ce qu'il ne gère pas : les événements récurrents (RRULE). Ils sont lus comme une seule occurrence.
 */
public final class IcsParser {

    public record Entry(String uid, String summary, Instant start, Instant end, boolean allDay) {}

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");

    private IcsParser() {}

    public static List<Entry> parse(String ics, ZoneId defaultZone) {
        List<Entry> entries = new ArrayList<>();
        Map<String, String[]> current = null;                 // nom de propriété -> [paramètres, valeur]
        for (String line : unfold(ics)) {
            if (line.equals("BEGIN:VEVENT")) {
                current = new LinkedHashMap<>();
            } else if (line.equals("END:VEVENT")) {
                if (current != null) {
                    Entry entry = toEntry(current, defaultZone);
                    if (entry != null) entries.add(entry);
                }
                current = null;
            } else if (current != null) {
                int colon = line.indexOf(':');
                if (colon < 0) continue;
                String head = line.substring(0, colon);
                int semicolon = head.indexOf(';');
                String name = semicolon < 0 ? head : head.substring(0, semicolon);
                String params = semicolon < 0 ? "" : head.substring(semicolon + 1);
                current.putIfAbsent(name.toUpperCase(), new String[]{params, line.substring(colon + 1)});
            }
        }
        return entries;
    }

    /** Une ligne longue est coupée, et sa suite commence par un espace : on recolle. */
    private static List<String> unfold(String ics) {
        List<String> lines = new ArrayList<>();
        for (String raw : ics.split("\\R")) {
            if ((raw.startsWith(" ") || raw.startsWith("\t")) && !lines.isEmpty()) {
                lines.set(lines.size() - 1, lines.get(lines.size() - 1) + raw.substring(1));
            } else if (!raw.isBlank()) {
                lines.add(raw.stripTrailing());
            }
        }
        return lines;
    }

    private static Entry toEntry(Map<String, String[]> props, ZoneId defaultZone) {
        String[] uid = props.get("UID");
        String[] start = props.get("DTSTART");
        if (uid == null || start == null) return null;        // événement inutilisable : on l'ignore
        boolean allDay = start[0].contains("VALUE=DATE") || start[1].length() == 8;
        Instant from = toInstant(start, defaultZone);
        String[] end = props.get("DTEND");
        Instant to = end != null ? toInstant(end, defaultZone)
                : allDay ? from.plusSeconds(24 * 3600) : from.plusSeconds(3600);
        String summary = props.containsKey("SUMMARY") ? unescape(props.get("SUMMARY")[1]) : "(sans titre)";
        return new Entry(uid[1], summary, from, to, allDay);
    }

    private static Instant toInstant(String[] property, ZoneId defaultZone) {
        String params = property[0];
        String value = property[1].trim();
        if (value.length() == 8) {                            // 20261203 : journée entière
            return LocalDate.parse(value, DATE).atStartOfDay(defaultZone).toInstant();
        }
        if (value.endsWith("Z")) {                            // 20261203T170000Z : heure UTC
            return LocalDateTime.parse(value.substring(0, 15), DATE_TIME).toInstant(ZoneOffset.UTC);
        }
        ZoneId zone = defaultZone;                            // DTSTART;TZID=Europe/Paris:20261203T180000
        for (String param : params.split(";")) {
            if (param.toUpperCase().startsWith("TZID=")) {
                try { zone = ZoneId.of(param.substring(5)); } catch (Exception ignored) { zone = defaultZone; }
            }
        }
        return LocalDateTime.parse(value.substring(0, 15), DATE_TIME).atZone(zone).toInstant();
    }

    private static String unescape(String text) {
        return text.replace("\\n", " ").replace("\\N", " ").replace("\\,", ",").replace("\\;", ";");
    }
}