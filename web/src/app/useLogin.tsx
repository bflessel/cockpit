import { useState } from "react";
import type { FormEvent } from "react";

export function useLogin(signIn: (form: FormData) => Promise<boolean>) {
    const [failed, setFailed] = useState(false);
    const submit = async (e: FormEvent<HTMLFormElement>) => {
        e.preventDefault();
        const ok = await signIn(new FormData(e.currentTarget));
        setFailed(!ok);
    };
    return { failed, submit };
}
export type LoginModel = ReturnType<typeof useLogin>;