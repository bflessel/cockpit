import { ActivityView } from "./ActivityView";
import { useActivity } from "./useActivity";

export default function Activity() {
    return <ActivityView {...useActivity()} />;
}