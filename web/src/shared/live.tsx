// Une seule connexion vers /api/live pour toute la page, partagée par tous les écrans.
const listeners = new Set<() => void>();
let source: EventSource | null = null;

/** Appelle listener à chaque changement signalé par le serveur. Renvoie la fonction de désabonnement. */
export function onChanged(listener: () => void): () => void {
    listeners.add(listener);
    if (!source) {
        source = new EventSource("/api/live");
        source.addEventListener("changed", () => listeners.forEach((l) => l()));
    }
    return () => {
        listeners.delete(listener);
        if (listeners.size === 0) {
            source?.close();
            source = null;
        }
    };
}