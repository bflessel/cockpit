import { useSyncExternalStore } from "react";
import { applyUpdate, isUpdateReady, subscribeToUpdate } from "../shared/serviceWorker";

export function useUpdate() {
    const ready = useSyncExternalStore(subscribeToUpdate, isUpdateReady, () => false);
    return { ready, reload: applyUpdate };
}
