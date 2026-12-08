import type { LoginModel } from "./useLogin";

export function LoginView({ failed, submit }: LoginModel) {
    return (
        <main className="login">
            <form className="card stack" onSubmit={submit}>
                <h1>Cockpit</h1>
                <label>Identifiant <input name="username" autoComplete="username" required /></label>
                <label>Mot de passe <input name="password" type="password" autoComplete="current-password" required /></label>
                <button>Se connecter</button>
                {failed && <p className="notice error" role="alert">Identifiant ou mot de passe incorrect.</p>}
            </form>
        </main>
    );
}