package fr.night.slavemc.registry;

import fr.night.slavemc.ko.KoManager;
import fr.night.slavemc.net.payload.KoRecoverC2SPayload;
import fr.night.slavemc.net.payload.KoStateSyncS2CPayload;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/**
 * Enregistrement réseau central : TOUS les payloads du mod (S2C et C2S) passent ici,
 * et tous les handlers C2S revalident l'autorité côté serveur (jamais confiance au client).
 */
public final class ModPayloads {
    private ModPayloads() {
    }

    public static void init() {
        // --- Types S2C ---
        PayloadTypeRegistry.playS2C().register(KoStateSyncS2CPayload.TYPE, KoStateSyncS2CPayload.STREAM_CODEC);

        // --- Types C2S ---
        PayloadTypeRegistry.playC2S().register(KoRecoverC2SPayload.TYPE, KoRecoverC2SPayload.STREAM_CODEC);

        // --- Handlers serveur (exécutés sur le thread serveur) ---
        ServerPlayNetworking.registerGlobalReceiver(KoRecoverC2SPayload.TYPE, (payload, context) ->
                KoManager.tryRecover(context.player()));
    }
}
