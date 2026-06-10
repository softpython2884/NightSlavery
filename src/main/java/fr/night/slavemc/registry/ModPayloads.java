package fr.night.slavemc.registry;

import fr.night.slavemc.ko.KoManager;
import fr.night.slavemc.net.ScepterServerHandler;
import fr.night.slavemc.net.VillagerMenuServerHandler;
import fr.night.slavemc.net.payload.GuardActionC2SPayload;
import fr.night.slavemc.net.payload.KoRecoverC2SPayload;
import fr.night.slavemc.net.payload.KoStateSyncS2CPayload;
import fr.night.slavemc.net.payload.OpenGuardMenuS2CPayload;
import fr.night.slavemc.net.payload.OpenPrisonerMenuS2CPayload;
import fr.night.slavemc.net.payload.OpenScepterMenuS2CPayload;
import fr.night.slavemc.net.payload.CagedSyncS2CPayload;
import fr.night.slavemc.net.payload.CarryC2SPayload;
import fr.night.slavemc.net.payload.OpenWorkerMenuS2CPayload;
import fr.night.slavemc.net.payload.PrisonerActionC2SPayload;
import fr.night.slavemc.net.payload.WorkerActionC2SPayload;
import fr.night.slavemc.net.payload.ScepterActionC2SPayload;
import fr.night.slavemc.net.payload.ScepterDashboardS2CPayload;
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
        PayloadTypeRegistry.playS2C().register(OpenScepterMenuS2CPayload.TYPE, OpenScepterMenuS2CPayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(ScepterDashboardS2CPayload.TYPE, ScepterDashboardS2CPayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(fr.night.slavemc.net.payload.SlaveStateSyncS2CPayload.TYPE,
                fr.night.slavemc.net.payload.SlaveStateSyncS2CPayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(OpenGuardMenuS2CPayload.TYPE, OpenGuardMenuS2CPayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(OpenPrisonerMenuS2CPayload.TYPE, OpenPrisonerMenuS2CPayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(OpenWorkerMenuS2CPayload.TYPE, OpenWorkerMenuS2CPayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(CagedSyncS2CPayload.TYPE, CagedSyncS2CPayload.STREAM_CODEC);

        // --- Types C2S ---
        PayloadTypeRegistry.playC2S().register(KoRecoverC2SPayload.TYPE, KoRecoverC2SPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(ScepterActionC2SPayload.TYPE, ScepterActionC2SPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(GuardActionC2SPayload.TYPE, GuardActionC2SPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(PrisonerActionC2SPayload.TYPE, PrisonerActionC2SPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(WorkerActionC2SPayload.TYPE, WorkerActionC2SPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(CarryC2SPayload.TYPE, CarryC2SPayload.STREAM_CODEC);

        // --- Handlers serveur (exécutés sur le thread serveur) ---
        ServerPlayNetworking.registerGlobalReceiver(KoRecoverC2SPayload.TYPE, (payload, context) ->
                KoManager.tryRecover(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(ScepterActionC2SPayload.TYPE, (payload, context) ->
                ScepterServerHandler.handle(payload, context.player()));
        ServerPlayNetworking.registerGlobalReceiver(GuardActionC2SPayload.TYPE, (payload, context) ->
                VillagerMenuServerHandler.handleGuardAction(payload, context.player()));
        ServerPlayNetworking.registerGlobalReceiver(PrisonerActionC2SPayload.TYPE, (payload, context) ->
                VillagerMenuServerHandler.handlePrisonerAction(payload, context.player()));
        ServerPlayNetworking.registerGlobalReceiver(WorkerActionC2SPayload.TYPE, (payload, context) ->
                VillagerMenuServerHandler.handleWorkerAction(payload, context.player()));
        ServerPlayNetworking.registerGlobalReceiver(CarryC2SPayload.TYPE, (payload, context) ->
                fr.night.slavemc.capture.CarryManager.handleToggle(context.player(), payload.entityId()));
    }
}
