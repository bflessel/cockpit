import { describe, expect, it } from "vitest";
import swLibSource from "../../public/sw-lib.js?raw";

type PushPayload = { title: string; body: string; url: string };
type SwLib = {
    chooseStrategy(method: string, url: string, mode: string, origin: string): string;
    assetsReferencedBy(html: string): string[];
    staleCacheNames(names: string[], currentName: string): string[];
    parsePushPayload(text: string): PushPayload;
    sameOriginUrl(url: unknown, origin: string): string;
};

const lib = new Function(
    swLibSource + "\nreturn { chooseStrategy, assetsReferencedBy, staleCacheNames, parsePushPayload, sameOriginUrl };",
)() as SwLib;

const ORIGIN = "https://cockpit.flessel.dev";

describe("chooseStrategy", () => {
    it("never handles the API, including the live event stream", () => {
        expect(lib.chooseStrategy("GET", ORIGIN + "/api/live", "cors", ORIGIN)).toBe("bypass");
        expect(lib.chooseStrategy("GET", ORIGIN + "/api/tasks", "cors", ORIGIN)).toBe("bypass");
        expect(lib.chooseStrategy("GET", ORIGIN + "/api", "navigate", ORIGIN)).toBe("bypass");
    });
    it("bypasses non-GET and cross-origin requests", () => {
        expect(lib.chooseStrategy("POST", ORIGIN + "/assets/a.js", "cors", ORIGIN)).toBe("bypass");
        expect(lib.chooseStrategy("GET", "https://example.com/assets/a.js", "cors", ORIGIN)).toBe("bypass");
    });
    it("treats navigations as pages", () => {
        expect(lib.chooseStrategy("GET", ORIGIN + "/", "navigate", ORIGIN)).toBe("page");
        expect(lib.chooseStrategy("GET", ORIGIN + "/#taches", "navigate", ORIGIN)).toBe("page");
    });
    it("treats hashed build files as assets", () => {
        expect(lib.chooseStrategy("GET", ORIGIN + "/assets/index-abc123.js", "cors", ORIGIN)).toBe("asset");
    });
    it("uses the network for other same-origin files", () => {
        expect(lib.chooseStrategy("GET", ORIGIN + "/manifest.webmanifest", "cors", ORIGIN)).toBe("network");
        expect(lib.chooseStrategy("GET", ORIGIN + "/apiary.png", "no-cors", ORIGIN)).toBe("network");
    });
});

describe("assetsReferencedBy", () => {
    it("lists each hashed asset of the built page once", () => {
        const html = `<script type="module" crossorigin src="/assets/index-AbC.js"></script>
            <link rel="modulepreload" href="/assets/react-XyZ.js"><link rel="stylesheet" href="/assets/index-AbC.css">
            <link rel="modulepreload" href="/assets/react-XyZ.js">`;
        expect(lib.assetsReferencedBy(html)).toEqual(["/assets/index-AbC.js", "/assets/react-XyZ.js", "/assets/index-AbC.css"]);
    });
    it("returns nothing when the page references no asset", () => {
        expect(lib.assetsReferencedBy("<p>hello</p>")).toEqual([]);
    });
});

describe("staleCacheNames", () => {
    it("keeps the current cache and caches owned by others", () => {
        expect(lib.staleCacheNames(["cockpit-old", "cockpit-new", "other"], "cockpit-new")).toEqual(["cockpit-old"]);
    });
});

describe("parsePushPayload", () => {
    it("reads title, body and url from JSON", () => {
        expect(lib.parsePushPayload('{"title":"Courses","body":"Pain","url":"/#taches"}')).toEqual({
            title: "Courses",
            body: "Pain",
            url: "/#taches",
        });
    });
    it("falls back to defaults for missing or invalid fields", () => {
        expect(lib.parsePushPayload('{"title":3}')).toEqual({ title: "Cockpit", body: "", url: "/" });
        expect(lib.parsePushPayload("")).toEqual({ title: "Cockpit", body: "", url: "/" });
        expect(lib.parsePushPayload("null")).toEqual({ title: "Cockpit", body: "", url: "/" });
    });
    it("uses plain text as the body", () => {
        expect(lib.parsePushPayload("Hello")).toEqual({ title: "Cockpit", body: "Hello", url: "/" });
    });
});

describe("sameOriginUrl", () => {
    it("resolves relative urls against the origin", () => {
        expect(lib.sameOriginUrl("/#semaine", ORIGIN)).toBe(ORIGIN + "/#semaine");
    });
    it("refuses other origins and scripts", () => {
        expect(lib.sameOriginUrl("https://evil.example/", ORIGIN)).toBe(ORIGIN + "/");
        expect(lib.sameOriginUrl("javascript:alert(1)", ORIGIN)).toBe(ORIGIN + "/");
        expect(lib.sameOriginUrl(undefined, ORIGIN)).toBe(ORIGIN + "/");
    });
});
