import { describe, expect, it } from "vitest";
import { isValidTitle, split } from "./task";

describe("isValidTitle", () => {
    it("refuse un titre vide ou fait d'espaces", () => {
        expect(isValidTitle("")).toBe(false);
        expect(isValidTitle("   ")).toBe(false);
    });
    it("refuse plus de 120 caractères", () => {
        expect(isValidTitle("a".repeat(121))).toBe(false);
    });
    it("accepte un titre ordinaire", () => {
        expect(isValidTitle("Acheter du pain")).toBe(true);
    });
});

describe("split", () => {
    it("sépare le fait de l'à-faire", () => {
        const tasks = [
            { id: "1", title: "a", assignee: null, done: false },
            { id: "2", title: "b", assignee: null, done: true },
        ];
        const { todo, done } = split(tasks);
        expect(todo.map((t) => t.id)).toEqual(["1"]);
        expect(done.map((t) => t.id)).toEqual(["2"]);
    });
});