/** Lit une liste. Lève une erreur si le back refuse ou répond autre chose qu'une liste. */
export async function getList<T>(url: string): Promise<T[]> {
    const r = await fetch(url);
    if (!r.ok) throw new Error("HTTP " + r.status);
    const data = await r.json();
    if (!Array.isArray(data)) throw new Error("Réponse inattendue");
    return data;
}

/** Lit un objet. Répond null si le back refuse (non connecté, par exemple). */
export async function getOne<T>(url: string): Promise<T | null> {
    try {
        const r = await fetch(url);
        return r.ok ? ((await r.json()) as T) : null;
    } catch {
        return null;
    }
}

/** Envoie un POST en JSON. Répond vrai si le back a accepté. */
export async function send(path: string, body?: unknown): Promise<boolean> {
    try {
        const init: RequestInit = { method: "POST" };
        if (body != null) {
            init.headers = { "Content-Type": "application/json" };
            init.body = JSON.stringify(body);
        }
        return (await fetch(path, init)).ok;
    } catch {
        return false;
    }
}

/** Envoie un formulaire classique (la connexion). */
export async function sendForm(path: string, form: FormData): Promise<boolean> {
    try {
        return (await fetch(path, { method: "POST", body: new URLSearchParams(form as never) })).ok;
    } catch {
        return false;
    }
}