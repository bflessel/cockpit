import { describe, expect, it } from "vitest";
import { base64UrlToBytes, isPushSupported, sameKey } from "./push";

describe("base64UrlToBytes", () => {
    it("decodes unpadded base64url", () => {
        expect([...base64UrlToBytes("-_8")]).toEqual([0xfb, 0xff]);
        expect([...base64UrlToBytes("AQID")]).toEqual([1, 2, 3]);
        expect([...base64UrlToBytes("AQ")]).toEqual([1]);
    });
});

describe("sameKey", () => {
    it("compares the stored key with the expected bytes", () => {
        const expected = new Uint8Array([1, 2, 3]);
        expect(sameKey(new Uint8Array([1, 2, 3]).buffer, expected)).toBe(true);
        expect(sameKey(new Uint8Array([1, 2, 4]).buffer, expected)).toBe(false);
        expect(sameKey(new Uint8Array([1, 2]).buffer, expected)).toBe(false);
        expect(sameKey(null, expected)).toBe(false);
    });
});

describe("isPushSupported", () => {
    it("is false outside a browser", () => {
        expect(isPushSupported()).toBe(false);
    });
});
