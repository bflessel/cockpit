import type { Status } from "./useLiveList";

type Props = { status: Status; count: number; empty: string; onRetry: () => void };

/** Ce qu'on affiche quand il n'y a pas (encore) de liste à montrer. */
export function Feedback({ status, count, empty, onRetry }: Props) {
    if (status === "error")
        return (
            <p className="notice error" role="alert">
                Impossible de charger ces données.{" "}
                <button type="button" className="ghost" onClick={onRetry}>Réessayer</button>
            </p>
        );
    if (count > 0) return null;
    return <p className="notice">{status === "loading" ? "Chargement…" : empty}</p>;
}