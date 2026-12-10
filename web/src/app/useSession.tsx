import { useEffect, useState } from "react";
import { getOne, send, sendForm } from "../shared/api";

export type Me = { username: string; people: string[] };
export type Session = { status: "loading" } | { status: "anonymous" } | { status: "signedIn"; me: Me };

async function fetchCurrentSession(): Promise<Session> {
    const me = await getOne<Me>("/api/me");
    return me ? { status: "signedIn", me } : { status: "anonymous" };
}

export function useSession() {
    const [session, setSession] = useState<Session>({ status: "loading" });

    useEffect(() => {
        let stillMounted = true;
        fetchCurrentSession().then((current) => {
            if (stillMounted) setSession(current);
        });
        return () => {
            stillMounted = false;
        };
    }, []);

    const signIn = async (form: FormData) => {
        const accepted = await sendForm("/api/login", form);
        if (accepted) setSession(await fetchCurrentSession());
        return accepted;
    };
    const signOut = async () => {
        await send("/api/logout");
        setSession({ status: "anonymous" });
    };

    return { session, signIn, signOut };
}
