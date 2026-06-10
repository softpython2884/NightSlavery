package fr.night.slavemc.client;

/**
 * Cache client de l'état du joueur local (alimenté par les payloads S2C).
 * Sert uniquement à l'affichage (HUD/écrans) et au gating d'input —
 * l'autorité reste TOUJOURS côté serveur.
 */
public final class ClientState {
    private ClientState() {
    }

    // --- K.O. ---
    public static volatile boolean koDowned = false;
    public static volatile long koRecoverAtTick = 0L;
    public static volatile long koAutoRecoverAtTick = 0L;

    public static void setKo(boolean downed, long recoverAt, long autoRecoverAt) {
        koDowned = downed;
        koRecoverAtTick = recoverAt;
        koAutoRecoverAtTick = autoRecoverAt;
    }

    public static void reset() {
        setKo(false, 0L, 0L);
    }
}
