type WorkerLike = EventTarget & { state: string; postMessage(message: unknown): void };
type RegistrationLike = EventTarget & { waiting: WorkerLike | null; installing: WorkerLike | null };

const UPDATE_CHECK_INTERVAL_MS = 60 * 60 * 1000;
const listeners = new Set<() => void>();
let waitingWorker: WorkerLike | null = null;
let reloading = false;

export function watchForWaitingWorker(
    registration: RegistrationLike,
    hasController: () => boolean,
    onWaiting: (worker: WorkerLike) => void,
): void {
    if (registration.waiting && hasController()) onWaiting(registration.waiting);
    registration.addEventListener("updatefound", () => {
        const worker = registration.installing;
        if (!worker) return;
        worker.addEventListener("statechange", () => {
            if (worker.state === "installed" && hasController()) onWaiting(worker);
        });
    });
}

function setWaitingWorker(worker: WorkerLike): void {
    waitingWorker = worker;
    listeners.forEach((listener) => listener());
}

export function subscribeToUpdate(listener: () => void): () => void {
    listeners.add(listener);
    return () => listeners.delete(listener);
}

export function isUpdateReady(): boolean {
    return waitingWorker !== null;
}

function reloadOnce(): void {
    if (reloading) return;
    reloading = true;
    window.location.reload();
}

export function applyUpdate(): void {
    const worker = waitingWorker;
    if (!worker) return;
    if (worker.state === "activated" || worker.state === "redundant") return reloadOnce();
    navigator.serviceWorker.addEventListener("controllerchange", reloadOnce, { once: true });
    worker.addEventListener("statechange", () => {
        if (worker.state === "activated") reloadOnce();
    });
    worker.postMessage({ type: "SKIP_WAITING" });
}

async function register(): Promise<void> {
    const registration = await navigator.serviceWorker.register("/sw.js");
    watchForWaitingWorker(registration, () => navigator.serviceWorker.controller !== null, setWaitingWorker);
    const checkForUpdate = () => registration.update().catch(() => undefined);
    document.addEventListener("visibilitychange", () => {
        if (document.visibilityState === "visible") checkForUpdate();
    });
    setInterval(checkForUpdate, UPDATE_CHECK_INTERVAL_MS);
}

export function registerServiceWorker(): void {
    if (!("serviceWorker" in navigator)) return;
    const start = () => register().catch((error) => console.warn("Service worker registration failed:", error));
    if (document.readyState === "complete") start();
    else window.addEventListener("load", start, { once: true });
}
