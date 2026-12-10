export function isPushSupported(): boolean {
    return (
        typeof window !== "undefined" &&
        "serviceWorker" in navigator &&
        "PushManager" in window &&
        "Notification" in window
    );
}

export function isInstalledApp(): boolean {
    if (typeof window === "undefined") return false;
    const iosStandalone = (navigator as Navigator & { standalone?: boolean }).standalone === true;
    return iosStandalone || window.matchMedia("(display-mode: standalone)").matches;
}

export function base64UrlToBytes(base64Url: string): Uint8Array<ArrayBuffer> {
    const base64 = (base64Url + "=".repeat((4 - (base64Url.length % 4)) % 4)).replace(/-/g, "+").replace(/_/g, "/");
    const binary = atob(base64);
    const bytes = new Uint8Array(new ArrayBuffer(binary.length));
    for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
    return bytes;
}

export function sameKey(current: ArrayBuffer | null | undefined, expected: Uint8Array): boolean {
    if (!current || current.byteLength !== expected.byteLength) return false;
    const view = new Uint8Array(current);
    return view.every((byte, i) => byte === expected[i]);
}

export async function subscribe(vapidPublicKey: string): Promise<PushSubscriptionJSON> {
    if (!isPushSupported()) throw new Error("Push notifications are not supported on this device");
    const permission = await Notification.requestPermission();
    if (permission !== "granted") throw new Error("Notification permission " + permission);
    const registration = await navigator.serviceWorker.ready;
    const applicationServerKey = base64UrlToBytes(vapidPublicKey);
    const existing = await registration.pushManager.getSubscription();
    if (existing && sameKey(existing.options.applicationServerKey, applicationServerKey)) return existing.toJSON();
    await existing?.unsubscribe();
    const subscription = await registration.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey });
    return subscription.toJSON();
}
