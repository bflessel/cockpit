import { dayLabel, hourOf, isoDay } from "../shared/dates";

export type Entry = { owner: string; uid: string; summary: string; start: string; end: string; allDay: boolean };
export type DayColumn = {
    key: string;
    label: string;
    today: boolean;
    entries: { key: string; time: string; summary: string; person: number }[];
};

/** Range les rendez-vous dans les sept colonnes de la semaine, prêts à afficher. */
export function toColumns(days: Date[], entries: Entry[], people: string[], today: Date): DayColumn[] {
    return days.map((day) => ({
        key: isoDay(day),
        label: dayLabel(day),
        today: isoDay(day) === isoDay(today),
        entries: entries
            .filter((e) => isoDay(new Date(e.start)) === isoDay(day))
            .map((e) => ({
                key: e.owner + e.uid,
                time: e.allDay ? "" : hourOf(e.start),
                summary: e.summary,
                person: Math.max(0, people.indexOf(e.owner)),
            })),
    }));
}