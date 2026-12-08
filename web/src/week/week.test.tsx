import { describe, expect, it } from "vitest";
import { weekOf } from "../shared/dates";
import { toColumns } from "./week";

const days = weekOf(new Date(2026, 11, 9));
const entry = (owner: string, start: Date, allDay = false) => ({
    owner, uid: "u1", summary: "Dentiste", start: start.toISOString(), end: start.toISOString(), allDay,
});

describe("toColumns", () => {
    it("place un rendez-vous dans la colonne de son jour", () => {
        const columns = toColumns(days, [entry("toi", new Date(2026, 11, 9, 14, 30))], ["toi", "elle"], new Date(2026, 11, 9));
        expect(columns.map((c) => c.entries.length)).toEqual([0, 0, 1, 0, 0, 0, 0]);
        expect(columns[2].today).toBe(true);
    });
    it("donne à chaque personne son numéro de couleur", () => {
        const columns = toColumns(days, [entry("elle", new Date(2026, 11, 7, 9, 0))], ["toi", "elle"], new Date(2026, 11, 9));
        expect(columns[0].entries[0].person).toBe(1);
    });
    it("n'affiche pas d'heure pour une journée entière", () => {
        const columns = toColumns(days, [entry("toi", new Date(2026, 11, 8), true)], ["toi", "elle"], new Date(2026, 11, 9));
        expect(columns[1].entries[0].time).toBe("");
    });
});