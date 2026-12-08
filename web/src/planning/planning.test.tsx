import { describe, expect, it } from "vitest";
import { slotError } from "./planning";

describe("slotError", () => {
    it("refuse une fin avant le début", () => {
        expect(slotError({ start: "18:00", end: "17:00" })).not.toBe("");
    });
    it("refuse une durée nulle", () => {
        expect(slotError({ start: "18:00", end: "18:00" })).not.toBe("");
    });
    it("accepte un créneau normal", () => {
        expect(slotError({ start: "18:00", end: "19:30" })).toBe("");
    });
    it("ne dit rien d'un formulaire sans heures (la présence)", () => {
        expect(slotError({ day: "2026-12-09", place: "MAISON" })).toBe("");
    });
});