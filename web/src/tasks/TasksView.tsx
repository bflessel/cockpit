import { Feedback } from "../shared/Feedback";
import type { TasksModel } from "./useTasks";

/** Le balisage de la page des tâches. Aucun état, aucun appel réseau ici. */
export function TasksView(m: TasksModel) {
    return (
        <section className="card">
            <form className="row" onSubmit={m.add}>
                <label className="grow">Nouvelle tâche
                    <input value={m.title} onChange={(e) => m.setTitle(e.target.value)} maxLength={120} />
                </label>
                <label>Pour
                    <select value={m.assignee} onChange={(e) => m.setAssignee(e.target.value)}>
                        {m.people.map((p) => <option key={p}>{p}</option>)}
                    </select>
                </label>
                <button disabled={!m.canAdd}>Ajouter</button>
            </form>

            <Feedback status={m.status} count={m.count} empty="Rien à faire. Profitez-en." onRetry={m.reload} />

            <ul className="list">
                {m.todo.map((t) => (
                    <li key={t.id}>
                        <label className="check">
                            <input type="checkbox" checked={false} onChange={() => m.complete(t.id)} />
                            <span>{t.title}</span>
                            {t.assignee && <small className="tag">{t.assignee}</small>}
                        </label>
                    </li>
                ))}
            </ul>

            {m.done.length > 0 && (
                <details>
                    <summary>Terminées ({m.done.length})</summary>
                    <ul className="list">
                        {m.done.map((t) => (
                            <li key={t.id} className="done">
                                {t.title} {t.assignee && <small className="tag">{t.assignee}</small>}
                            </li>
                        ))}
                    </ul>
                </details>
            )}
        </section>
    );
}