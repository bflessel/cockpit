import type { Me } from "../app/useSession";
import { isoDay, weekOf } from "../shared/dates";
import { useLiveList } from "../shared/useLiveList";
import { toColumns } from "./week";
import type { Entry } from "./week";

export function useWeek(me: Me) {
    const today = new Date();
    const days = weekOf(today);
    const { items, status, reload } = useLiveList<Entry>("/api/week?start=" + isoDay(days[0]));
    return { columns: toColumns(days, items, me.people, today), count: items.length, status, reload };
}
export type WeekModel = ReturnType<typeof useWeek>;