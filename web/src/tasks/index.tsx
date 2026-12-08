import type { Me } from "../app/useSession";
import { TasksView } from "./TasksView";
import { useTasks } from "./useTasks";

export default function Tasks({ me }: { me: Me }) {
    return <TasksView {...useTasks(me)} />;
}