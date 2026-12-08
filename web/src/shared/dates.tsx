const pad = (n: number) => String(n).padStart(2, "0");

/** Le lundi de la semaine qui contient cette date, à minuit. */
export function mondayOf(date: Date): Date {
    const d = new Date(date.getFullYear(), date.getMonth(), date.getDate());
    d.setDate(d.getDate() - ((d.getDay() + 6) % 7));
    return d;
}

/** Les sept jours de la semaine qui contient cette date, du lundi au dimanche. */
export function weekOf(date: Date): Date[] {
    const monday = mondayOf(date);
    return [0, 1, 2, 3, 4, 5, 6].map((i) => new Date(monday.getFullYear(), monday.getMonth(), monday.getDate() + i));
}

/** AAAA-MM-JJ dans le fuseau du navigateur. */
export const isoDay = (d: Date) => d.getFullYear() + "-" + pad(d.getMonth() + 1) + "-" + pad(d.getDate());

export const hourOf = (iso: string) => new Date(iso).toLocaleTimeString("fr-FR", { hour: "2-digit", minute: "2-digit" });
export const dayLabel = (d: Date) => d.toLocaleDateString("fr-FR", { weekday: "short", day: "numeric" });
export const weekdayOf = (iso: string) => new Date(iso).toLocaleDateString("fr-FR", { weekday: "long" });