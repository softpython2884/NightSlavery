package fr.night.slavemc.client;

import fr.night.slavemc.net.payload.KoStateSyncS2CPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Réception des payloads S2C côté client (handlers exécutés sur le thread client). */
public final class ClientNetworking {
    private ClientNetworking() {
    }

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(KoStateSyncS2CPayload.TYPE, (payload, context) ->
                ClientState.setKo(payload.downed(), payload.recoverAtTick(), payload.autoRecoverAtTick()));

        // Nettoyage à la déconnexion (changement de serveur/monde)
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientState.reset());
    }
}
