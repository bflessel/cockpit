import { useEffect, useState } from "react";

type Hello = { message: string; serverTime: string };

export default function App() {
  const [hello, setHello] = useState<Hello | null>(null);
  const [error, setError] = useState(false);

  useEffect(() => {
    fetch("/api/hello")
        .then((r) => (r.ok ? r.json() : Promise.reject()))
        .then(setHello)
        .catch(() => setError(true));
  }, []);

  if (error) return <p>Le serveur ne répond pas.</p>;
  if (!hello) return <p>Chargement…</p>;
  return (
      <main>
        <h1>Cockpit</h1>
        <p>{hello.message}</p>
        <p>Heure du serveur : {new Date(hello.serverTime).toLocaleTimeString("fr-FR")}</p>
      </main>
  );
}