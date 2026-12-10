import type { ReactNode } from "react";
import type { Me } from "./useSession";
import Activity from "../activity";
import Planning from "../planning";
import Tasks from "../tasks";
import Week from "../week";
import Capture from "../capture/capture.tsx";
import Ask from "../capture/ask.tsx";


export type Page = { id: string; label: string; icon: string; render: (me: Me) => ReactNode };

// Ajouter une page à l'application, c'est ajouter une ligne ici. La première est la page d'accueil.
export const PAGES: Page[] = [
    { id: "semaine", label: "Semaine", icon: "📅", render: (me) => <Week me={me} /> },
    { id: "taches", label: "Tâches", icon: "✅", render: (me) => <Tasks me={me} /> },
    { id: "planning", label: "Planning", icon: "🧭", render: () => <Planning /> },
    { id: "activite", label: "Quoi de neuf", icon: "🔔", render: () => <Activity /> },
    { id: "saisie", label: "Saisie", icon: "✍️", render: () => <Capture /> },
    { id: "question", label: "Question", icon: "💬", render: () => <Ask /> },

];