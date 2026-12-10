import { useUpdate } from "./useUpdate";

type Props = { ready: boolean; reload: () => void };

export function UpdateBannerView({ ready, reload }: Props) {
    if (!ready) return null;
    return (
        <div className="update-banner" role="status">
            <span>Nouvelle version disponible</span>
            <button type="button" onClick={reload}>Recharger</button>
        </div>
    );
}

export function UpdateBanner() {
    return <UpdateBannerView {...useUpdate()} />;
}
