import { Feedback } from "../shared/Feedback";
import type { PlanningModel } from "./usePlanning";

export function PlanningView(m: PlanningModel) {
    return (
        <section className="card">
            <h2>Où je travaille</h2>
            <form className="row" onSubmit={m.savePresence}>
                <label>Jour <input type="date" name="day" required /></label>
                <label>Lieu
                    <select name="place">
                        <option value="MAISON">Maison</option>
                        <option value="BUREAU">Bureau</option>
                        <option value="ABSENT">Absent</option>
                    </select>
                </label>
                <button disabled={m.busy}>Enregistrer</button>
            </form>

            <h2>Je ne suis pas disponible</h2>
            <form className="row" onSubmit={m.saveUnavailable}>
                <label>Jour <input type="date" name="day" required /></label>
                <label>De <input type="time" name="start" required /></label>
                <label>À <input type="time" name="end" required /></label>
                <button disabled={m.busy}>Ajouter</button>
            </form>
            <p className="notice" role="status">{m.message}</p>

            <h2>Conflits de la semaine</h2>
            <Feedback status={m.conflicts.status} count={m.conflicts.lines.length} empty="Aucun conflit cette semaine." onRetry={m.conflicts.reload} />
            <ul className="list">
                {m.conflicts.lines.map((c, i) => (
                    <li key={i} className="conflict">
                        <strong>{c.when}</strong> {c.message}
                    </li>
                ))}
            </ul>

            <h2>Rappels</h2>
            <Feedback status={m.notifications.status} count={m.notifications.items.length} empty="Aucun rappel." onRetry={m.notifications.reload} />
            <ul className="list">
                {m.notifications.items.map((n, i) => <li key={i}>{n.message}</li>)}
            </ul>
        </section>
    );
}