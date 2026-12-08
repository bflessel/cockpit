import { PlanningView } from "./PlanningView";
import { usePlanning } from "./usePlanning";

export default function Planning() {
    return <PlanningView {...usePlanning()} />;
}