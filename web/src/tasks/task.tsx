export type Task = { id: string; title: string; assignee: string | null; done: boolean };

/** Un titre est valable s'il n'est pas vide et tient en 120 caractères (la limite du back). */
export const isValidTitle = (title: string) => title.trim().length > 0 && title.trim().length <= 120;

/** Sépare ce qui reste à faire de ce qui est fait. */
export function split(tasks: Task[]) {
    return { todo: tasks.filter((t) => !t.done), done: tasks.filter((t) => t.done) };
}