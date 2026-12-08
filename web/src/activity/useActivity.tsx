import { useLiveList } from "../shared/useLiveList";
import { toActivityLine } from "./activity";
import type { Line } from "./activity";

export function useActivity() {
    const { items, status, reload } = useLiveList<Line>("/api/activity");
    return { lines: items.map(toActivityLine), status, reload };
}
export type ActivityModel = ReturnType<typeof useActivity>;