import { useCallback, useEffect, useState } from "react";
import { getOne, send, sendForm } from "../shared/api";

export type Me = { username: string; people: string[] };
export type Session = { status: "loading" } | { status: "anonymous" } | { status: "signedIn"; me: Me };

/** Qui est connecté, et comment entrer ou sortir. */
export function useSession() {
    const [session, setSession] = useState<Session>({ status: "loading" });

    const refresh = useCallback(async () => {
        const me = await getOne<Me>("/api/me");
        setSession(me ? { status: "signedIn", me } : { status: "anonymous" });
    }, []);
    useEffect(() => {
        refresh();
    }, [refresh]);

    const signIn = async (form: FormData) => {
        const ok = await sendForm("/api/login", form);
        if (ok) await refresh();
        return ok;
    };
    const signOut = async () => {
        await send("/api/logout");
        setSession({ status: "anonymous" });
    };

    return { session, signIn, signOut };
}