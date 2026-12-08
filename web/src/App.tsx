import {type FormEvent, useEffect, useState } from "react";
import Week from "./Week";

type Me = { username: string; people: string[] };
type Task = { id: string; title: string; assignee: string | null; done: boolean };

export default function App() {
    const [me, setMe] = useState<Me | null | undefined>(undefined);

    const loadMe = () =>
        fetch("/api/me").then((r) => (r.ok ? r.json() : null)).then(setMe).catch(() => setMe(null));
    useEffect(() => { loadMe(); }, []);

    if (me === undefined) return <p>Chargement…</p>;
    if (me === null) return <Login onDone={loadMe} />;
    return (
        <>
            <Week />
            <Tasks me={me} />
        </>
    );;
}

function Login({ onDone }: { onDone: () => void }) {
    const [failed, setFailed] = useState(false);
    const submit = async (e: FormEvent<HTMLFormElement>) => {
        e.preventDefault();
        const body = new URLSearchParams(new FormData(e.currentTarget) as never);
        const r = await fetch("/api/login", { method: "POST", body });
        if (r.ok) onDone(); else setFailed(true);
    };
    return (
        <form onSubmit={submit}>
            <h1>Cockpit</h1>
            <input name="username" placeholder="Identifiant" autoComplete="username" />
            <input name="password" type="password" placeholder="Mot de passe" autoComplete="current-password" />
            <button>Se connecter</button>
            {failed && <p>Identifiant ou mot de passe incorrect.</p>}
        </form>
    );
}

function Tasks({ me }: { me: Me }) {
    const [tasks, setTasks] = useState<Task[]>([]);
    const [title, setTitle] = useState("");
    const [assignee, setAssignee] = useState(me.username);

    const load = () => fetch("/api/tasks").then((r) => r.json()).then(setTasks);

    useEffect(() => {
        load();
        const live = new EventSource("/api/live");
        live.addEventListener("changed", load);          // le serveur prévient, on recharge
        return () => live.close();
    }, []);

    const add = async (e: FormEvent) => {
        e.preventDefault();
        if (!title.trim()) return;
        await fetch("/api/tasks", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ title, assignee }),
        });
        setTitle("");
    };

    const complete = (id: string) => fetch("/api/tasks/" + id + "/complete", { method: "POST" });

    return (
        <main>
            <h1>Nos tâches</h1>
            <form onSubmit={add}>
                <input value={title} onChange={(e) => setTitle(e.target.value)} placeholder="Nouvelle tâche" />
                <select value={assignee} onChange={(e) => setAssignee(e.target.value)}>
                    {me.people.map((p) => <option key={p}>{p}</option>)}
                </select>
                <button>Ajouter</button>
            </form>
            <ul>
                {tasks.map((t) => (
                    <li key={t.id}>
                        <label>
                            <input type="checkbox" checked={t.done} disabled={t.done} onChange={() => complete(t.id)} />
                            {t.title} {t.assignee && <small>({t.assignee})</small>}
                        </label>
                    </li>
                ))}
            </ul>
        </main>
    );
}