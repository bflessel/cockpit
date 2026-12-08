import { Feedback } from "../shared/Feedback";
import type { WeekModel } from "./useWeek";

export function WeekView(m: WeekModel) {
    return (
        <section className="card">
            <Feedback status={m.status} count={m.count} empty="Aucun rendez-vous cette semaine." onRetry={m.reload} />
            <div className="week">
                {m.columns.map((day) => (
                    <section key={day.key} className={day.today ? "day today" : "day"}>
                        <h2>{day.label}</h2>
                        {day.entries.map((e) => (
                            <p key={e.key} className={"entry person-" + e.person}>
                                {e.time && <small>{e.time} </small>}
                                {e.summary}
                            </p>
                        ))}
                    </section>
                ))}
            </div>
        </section>
    );
}