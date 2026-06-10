package fr.night.slavemc.client;

import fr.night.slavemc.net.payload.KoRecoverC2SPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/**
 * Pendant un K.O. : appuyer sur [Saut] (une fois le délai écoulé) envoie la
 * demande de relevage. Le serveur revalide de toute façon.
 */
public final class KoClientInput {
    private KoClientInput() {
    }

    private static boolean requestSent = false;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!ClientState.koDowned) {
                requestSent = false;
                return;
            }
            if (client.player == null || client.level == null) {
                return;
            }
            long now = client.level.getGameTime();
            if (now >= ClientState.koRecoverAtTick
                    && client.options.keyJump.isDown()
                    && !requestSent
                    && ClientPlayNetworking.canSend(KoRecoverC2SPayload.TYPE)) {
                ClientPlayNetworking.send(KoRecoverC2SPayload.INSTANCE);
                requestSent = true;
            }
        });
    }
}
