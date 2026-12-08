import { useState } from "react";
import type { FormEvent } from "react";
import type { Me } from "../app/useSession";
import { send } from "../shared/api";
import { useLiveList } from "../shared/useLiveList";
import { isValidTitle, split } from "./task";
import type { Task } from "./task";

/** L'état et les actions de la page des tâches. Aucun balisage ici. */
export function useTasks(me: Me) {
    const { items, status, reload } = useLiveList<Task>("/api/tasks");
    const [title, setTitle] = useState("");
    const [assignee, setAssignee] = useState(me.username);

    const add = async (e: FormEvent) => {
        e.preventDefault();
        if (!isValidTitle(title)) return;
        if (await send("/api/tasks", { title: title.trim(), assignee })) setTitle("");
    };
    const complete = (id: string) => {
        void send("/api/tasks/" + id + "/complete");
    };

    return {
        ...split(items),
        count: items.length,
        status,
        reload,
        people: me.people,
        title,
        setTitle,
        assignee,
        setAssignee,
        canAdd: isValidTitle(title),
        add,
        complete,
    };
}
export type TasksModel = ReturnType<typeof useTasks>;