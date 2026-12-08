import { useState } from "react";
import type { FormEvent } from "react";
import { send } from "../shared/api";
import { isoDay, mondayOf } from "../shared/dates";
import { useLiveList } from "../shared/useLiveList";
import { slotError, toConflictLine } from "./planning";
import type { Conflict, Notification } from "./planning";

export function usePlanning() {
    const weekStart = isoDay(mondayOf(new Date()));
    const conflicts = useLiveList<Conflict>("/api/conflicts?start=" + weekStart);
    const notifications = useLiveList<Notification>("/api/notifications");
    const [message, setMessage] = useState("");
    const [busy, setBusy] = useState(false);

    const submit = (path: string) => async (e: FormEvent<HTMLFormElement>) => {
        e.preventDefault();
        const form = e.currentTarget;
        const values = Object.fromEntries(new FormData(form)) as Record<string, string>;
        const error = slotError(values);
        if (error) {
            setMessage(error);
            return;
        }
        setBusy(true);
        const ok = await send(path, values);
        setBusy(false);
        setMessage(ok ? "Enregistré." : "L'enregistrement a échoué, réessaie.");
        if (ok) form.reset();
    };

    return {
        conflicts: { ...conflicts, lines: conflicts.items.map(toConflictLine) },
        notifications,
        message,
        busy,
        savePresence: submit("/api/planning/presence"),
        saveUnavailable: submit("/api/planning/unavailable"),
    };
}
export type PlanningModel = ReturnType<typeof usePlanning>;