import { Feedback } from "../shared/Feedback";
import type { ActivityModel } from "./useActivity";

export function ActivityView(m: ActivityModel) {
    return (
        <section className="card">
            <Feedback status={m.status} count={m.lines.length} empty="Rien de neuf pour l'instant." onRetry={m.reload} />
            <ul className="list">
                {m.lines.map((l, i) => (
                    <li key={i}>
                        <small>{l.when}</small> {l.text}
                    </li>
                ))}
            </ul>
        </section>
    );
}