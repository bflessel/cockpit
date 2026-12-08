import { useEffect, useState } from "react";

type Entry = { owner: string; uid: string; summary: string; start: string; end: string; allDay: boolean };

const monday = () => {
    const d = new Date();
    d.setHours(0, 0, 0, 0);
    d.setDate(d.getDate() - ((d.getDay() + 6) % 7));
    return d;
};
const iso = (d: Date) =>
    d.getFullYear() + "-" + String(d.getMonth() + 1).padStart(2, "0") + "-" + String(d.getDate()).padStart(2, "0");
const COLORS: Record<string, string> = { toi: "#2747c7", elle: "#b3302a" };

export default function Week() {
    const [entries, setEntries] = useState<Entry[]>([]);
    const start = monday();
    const days = [...Array(7)].map((_, i) => new Date(start.getFullYear(), start.getMonth(), start.getDate() + i));

    const load = () =>
        fetch("/api/week?start=" + iso(start))
            .then((r) => (r.ok ? r.json() : Promise.reject(new Error("HTTP " + r.status))))
            .then((data) => Array.isArray(data) && setEntries(data))
            .catch((e) => console.error("Chargement de la semaine impossible :", e.message));    useEffect(() => {
        load();
        const live = new EventSource("/api/live");
        live.addEventListener("changed", load);
        return () => live.close();
    }, []);

    return (
        <main>
            <h1>Notre semaine</h1>
            <div style={{ display: "grid", gridTemplateColumns: "repeat(7, 1fr)", gap: 8 }}>
                {days.map((day) => (
                    <section key={iso(day)}>
                        <h2>{day.toLocaleDateString("fr-FR", { weekday: "short", day: "numeric" })}</h2>
                        {entries
                            .filter((e) => iso(new Date(e.start)) === iso(day))
                            .map((e) => (
                                <p key={e.owner + e.uid} style={{ borderLeft: "4px solid " + (COLORS[e.owner] ?? "#888"), paddingLeft: 6 }}>
                                    {!e.allDay && new Date(e.start).toLocaleTimeString("fr-FR", { hour: "2-digit", minute: "2-digit" })}{" "}
                                    {e.summary}
                                </p>
                            ))}
                    </section>
                ))}
            </div>
        </main>
    );
}