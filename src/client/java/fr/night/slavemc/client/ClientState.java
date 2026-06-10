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

    // --- En cage (overlay barreaux) ---
    public static volatile boolean caged = false;
    /** gameTime client jusqu'auquel l'overlay reste valide (ré-affirmé par le serveur). */
    public static volatile long cagedUntil = 0L;

    public static void setCaged(boolean inCage, long now) {
        caged = inCage;
        cagedUntil = inCage ? now + 40L : 0L;
    }

    // --- État captif (0=FREE, 1=ENSLAVED, 2=IMPRISONED) ---
    public static volatile byte captiveState = 0;
    public static volatile int escapeProgress = 0;
    public static volatile int freedomProgress = 0;

    public static void setKo(boolean downed, long recoverAt, long autoRecoverAt) {
        koDowned = downed;
        koRecoverAtTick = recoverAt;
        koAutoRecoverAtTick = autoRecoverAt;
    }

    public static void setCaptive(byte state, int escape, int freedom) {
        captiveState = state;
        escapeProgress = escape;
        freedomProgress = freedom;
    }

    public static boolean isImprisoned() {
        return captiveState == 2;
    }

    public static boolean isEnslaved() {
        return captiveState == 1;
    }

    public static void reset() {
        setKo(false, 0L, 0L);
        setCaptive((byte) 0, 0, 0);
        caged = false;
        cagedUntil = 0L;
    }
}
