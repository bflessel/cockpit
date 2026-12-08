import { useCallback, useEffect, useState } from "react";
import { getList } from "./api";
import { onChanged } from "./live";

export type Status = "loading" | "ready" | "error";

/** Une liste tenue à jour : chargée à l'affichage, rechargée à chaque signal du serveur. */
export function useLiveList<T>(url: string) {
    const [items, setItems] = useState<T[]>([]);
    const [status, setStatus] = useState<Status>("loading");

    const reload = useCallback(() => {
        getList<T>(url)
            .then((data) => {
                setItems(data);
                setStatus("ready");
            })
            .catch((e) => {
                console.error("Chargement impossible :", url, e);
                setStatus("error");              // on garde la dernière liste connue
            });
    }, [url]);

    useEffect(() => {
        reload();
        return onChanged(reload);
    }, [reload]);

    return { items, status, reload };
}