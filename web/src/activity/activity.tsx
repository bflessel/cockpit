export type Line = { kind: "CREATED" | "COMPLETED"; actor: string; title: string | null; at: string };

/** Une ligne du fil, prête à afficher. */
export function toActivityLine(l: Line) {
    const when = new Date(l.at).toLocaleString("fr-FR", { weekday: "short", hour: "2-digit", minute: "2-digit" });
    const verb = l.kind === "CREATED" ? "a ajouté" : "a terminé";
    return { when, text: l.actor + " " + verb + " « " + (l.title ?? "une tâche") + " »" };
}