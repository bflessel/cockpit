import { LoginView } from "./LoginView";
import { PAGES } from "./pages";
import { ShellView } from "./ShellView";
import { useLogin } from "./useLogin";
import { usePage } from "./usePage";
import { useSession } from "./useSession";

function Login({ signIn }: { signIn: (form: FormData) => Promise<boolean> }) {
    return <LoginView {...useLogin(signIn)} />;
}

export default function App() {
    const { session, signIn, signOut } = useSession();
    const page = usePage(PAGES);

    if (session.status === "loading") return <p className="notice">Chargement…</p>;
    if (session.status === "anonymous") return <Login signIn={signIn} />;
    return (
        <ShellView me={session.me} pages={PAGES} current={page} onSignOut={signOut}>
            {page.render(session.me)}
        </ShellView>
    );
}