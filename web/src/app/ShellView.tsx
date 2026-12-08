import type { ReactNode } from "react";
import type { Page } from "./pages";
import type { Me } from "./useSession";

type Props = { me: Me; pages: Page[]; current: Page; onSignOut: () => void; children: ReactNode };

/** La coquille : en-tête, navigation, et la page courante au milieu. */
export function ShellView({ me, pages, current, onSignOut, children }: Props) {
    return (
        <div className="shell">
            <header className="topbar">
                <strong className="brand">Cockpit</strong>
                <span className="who">{me.username}</span>
                <button type="button" className="ghost" onClick={onSignOut}>Se déconnecter</button>
            </header>
            <nav className="nav" aria-label="Navigation principale">
                {pages.map((p) => (
                    <a key={p.id} href={"#" + p.id} aria-current={p.id === current.id ? "page" : "false"}>
                        <span aria-hidden="true">{p.icon}</span>
                        {p.label}
                    </a>
                ))}
            </nav>
            <main className="content">
                <h1>{current.label}</h1>
                {children}
            </main>
        </div>
    );
}