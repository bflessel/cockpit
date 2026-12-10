import {type FormEvent, useState } from "react";

type Found = { kind: string; who: string; what: string; when: string };
type Answer = { found: boolean; answer: string; sources: Found[] };

export default function Ask() {
    const [question, setQuestion] = useState("");
    const [answer, setAnswer] = useState<Answer | null>(null);
    const [busy, setBusy] = useState(false);

    const submit = async (e: FormEvent) => {
        e.preventDefault();
        if (!question.trim()) return;
        setBusy(true);
        const r = await fetch("/api/ask", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ question }),
        });
        setAnswer(r.ok ? await r.json() : { found: false, answer: "L'assistant n'est pas disponible.", sources: [] });
        setBusy(false);
    };

    return (
        <section>
            <form onSubmit={submit}>
                <input value={question} onChange={(e) => setQuestion(e.target.value)} maxLength={300}
                       placeholder="Ex. : qu'est-ce qu'on a jeudi ?" />
                <button disabled={busy}>{busy ? "…" : "Demander"}</button>
            </form>
            {answer && <p>{answer.answer}</p>}
            {answer && answer.sources.length > 0 && (
                <>
                    <h3>D'après</h3>
                    <ul>
                        {answer.sources.map((s, i) => (
                            <li key={i}>{s.kind} · {s.what} · {s.who} · {s.when}</li>
                        ))}
                    </ul>
                </>
            )}
        </section>
    );
}