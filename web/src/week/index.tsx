import type { Me } from "../app/useSession";
import { useWeek } from "./useWeek";
import { WeekView } from "./WeekView";

export default function Week({ me }: { me: Me }) {
    return <WeekView {...useWeek(me)} />;
}