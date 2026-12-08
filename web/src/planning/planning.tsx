import { hourOf, weekdayOf } from "../shared/dates";

export type Conflict = { day: string; rule: string; message: string; start: string; end: string };
export type Notification = { message: string; createdAt: string };

/** Le message d'erreur d'un créneau, ou une chaîne vide s'il est valable. */
export function slotError(values: Record<string, string>): string {
    if (values.start && values.end && values.end <= values.start) return "L'heure de fin doit être après l'heure de début.";
    return "";
}

/** Un conflit prêt à afficher : « mardi 18:00–19:30 » et son explication. */
export function toConflictLine(c: Conflict) {
    return { when: weekdayOf(c.start) + " " + hourOf(c.start) + "–" + hourOf(c.end), message: c.message };
}