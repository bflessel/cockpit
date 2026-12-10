import {type FormEvent, useState } from "react";

type Proposal = {
    kind: "TACHE" | "INDISPONIBILITE"; title: string; date: string;
    start: string | null; end: string | null; assignee: string; understood: boolean;
};
type Result = { proposal: Proposal | null; problems: string[] };

const post = (path: string, body: unknown) =>
    fetch(path, { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(body) });

export default function Capture() {
    const [text, setText] = useState("");
    const [result, setResult] = useState<Result | null>(null);
    const [busy, setBusy] = useState(false);

    const propose = async (e: FormEvent) => {
        e.preventDefault();
        if (!text.trim()) return;
        setBusy(true);
        const r = await post("/api/capture", { text });
        setResult(r.ok ? await r.json() : { proposal: null, problems: ["L'assistant n'est pas disponible."] });
        setBusy(false);
    };

    const confirm = async () => {
        await post("/api/capture/confirm", result!.proposal);
        setResult(null);
        setText("");
    };

    const p = result?.proposal;
    return (
        <section>
            <form onSubmit={propose}>
                <input value={text} onChange={(e) => setText(e.target.value)} maxLength={200}
                       placeholder="Ex. : dentiste mardi 18h, c'est moi" />
                <button disabled={busy}>{busy ? "…" : "Proposer"}</button>
            </form>
            {result && result.problems.map((m) => <p key={m}>{m}</p>)}
            {p && result!.problems.length === 0 && (
                <div>
                    <p>
                        <strong>{p.kind === "TACHE" ? "Tâche" : "Indisponibilité"}</strong> : {p.title}, pour {p.assignee}, le{" "}
                        {new Date(p.date).toLocaleDateString("fr-FR", { weekday: "long", day: "numeric", month: "long" })}
                        {p.start && " de " + p.start.slice(0, 5)}{p.end && " à " + p.end.slice(0, 5)}
                    </p>
                    <button onClick={confirm}>Confirmer</button>
                    <button onClick={() => setResult(null)}>Annuler</button>
                </div>
            )}
        </section>
    );
}