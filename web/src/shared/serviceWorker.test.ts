import { describe, expect, it } from "vitest";
import { watchForWaitingWorker } from "./serviceWorker";

class FakeWorker extends EventTarget {
    state = "installing";
    postMessage() {}
    moveTo(state: string) {
        this.state = state;
        this.dispatchEvent(new Event("statechange"));
    }
}

class FakeRegistration extends EventTarget {
    waiting: FakeWorker | null = null;
    installing: FakeWorker | null = null;
    startUpdate(worker: FakeWorker) {
        this.installing = worker;
        this.dispatchEvent(new Event("updatefound"));
    }
}

describe("watchForWaitingWorker", () => {
    it("reports a worker already waiting when the page is controlled", () => {
        const registration = new FakeRegistration();
        registration.waiting = new FakeWorker();
        const seen: unknown[] = [];
        watchForWaitingWorker(registration, () => true, (w) => seen.push(w));
        expect(seen).toEqual([registration.waiting]);
    });

    it("reports a new worker once it is installed", () => {
        const registration = new FakeRegistration();
        const seen: unknown[] = [];
        watchForWaitingWorker(registration, () => true, (w) => seen.push(w));
        const worker = new FakeWorker();
        registration.startUpdate(worker);
        expect(seen).toEqual([]);
        worker.moveTo("installed");
        expect(seen).toEqual([worker]);
    });

    it("ignores the first install, when no worker controls the page yet", () => {
        const registration = new FakeRegistration();
        const seen: unknown[] = [];
        watchForWaitingWorker(registration, () => false, (w) => seen.push(w));
        const worker = new FakeWorker();
        registration.startUpdate(worker);
        worker.moveTo("installed");
        expect(seen).toEqual([]);
    });
});
