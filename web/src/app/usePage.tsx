import { useEffect, useState } from "react";
import type { Page } from "./pages";

const currentId = () => window.location.hash.slice(1);

/** La page courante, lue dans l'adresse (#taches) : un rechargement garde la même page. */
export function usePage(pages: Page[]): Page {
    const [id, setId] = useState(currentId);
    useEffect(() => {
        const onChange = () => setId(currentId());
        window.addEventListener("hashchange", onChange);
        return () => window.removeEventListener("hashchange", onChange);
    }, []);
    return pages.find((p) => p.id === id) ?? pages[0];
}