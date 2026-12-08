import { describe, expect, it } from "vitest";
import { isoDay, mondayOf, weekOf } from "./dates";

describe("mondayOf", () => {
    it("un dimanche appartient à la semaine qui se termine", () => {
        expect(isoDay(mondayOf(new Date(2026, 11, 13)))).toBe("2026-12-07");
    });
    it("un lundi est son propre lundi", () => {
        expect(isoDay(mondayOf(new Date(2026, 11, 7)))).toBe("2026-12-07");
    });
    it("traverse un changement d'année", () => {
        expect(isoDay(mondayOf(new Date(2027, 0, 1)))).toBe("2026-12-28");
    });
});

describe("weekOf", () => {
    it("donne sept jours, du lundi au dimanche", () => {
        const days = weekOf(new Date(2026, 11, 9)).map(isoDay);
        expect(days).toHaveLength(7);
        expect(days[0]).toBe("2026-12-07");
        expect(days[6]).toBe("2026-12-13");
    });
});