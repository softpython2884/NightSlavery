package fr.night.slavemc.client;

import fr.night.slavemc.client.screen.GuardControlScreen;
import fr.night.slavemc.client.screen.PrisonerControlScreen;
import fr.night.slavemc.client.screen.ScepterDashboardScreen;
import fr.night.slavemc.client.screen.ScepterManageScreen;
import fr.night.slavemc.client.screen.WorkerControlScreen;
import fr.night.slavemc.net.payload.CagedSyncS2CPayload;
import fr.night.slavemc.net.payload.KoStateSyncS2CPayload;
import fr.night.slavemc.net.payload.OpenGuardMenuS2CPayload;
import fr.night.slavemc.net.payload.OpenPrisonerMenuS2CPayload;
import fr.night.slavemc.net.payload.OpenScepterMenuS2CPayload;
import fr.night.slavemc.net.payload.OpenWorkerMenuS2CPayload;
import fr.night.slavemc.net.payload.ScepterDashboardS2CPayload;
import fr.night.slavemc.net.payload.SlaveStateSyncS2CPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Réception des payloads S2C côté client (handlers exécutés sur le thread client). */
public final class ClientNetworking {
    private ClientNetworking() {
    }

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(KoStateSyncS2CPayload.TYPE, (payload, context) ->
                ClientState.setKo(payload.downed(), payload.recoverAtTick(), payload.autoRecoverAtTick()));

        ClientPlayNetworking.registerGlobalReceiver(CagedSyncS2CPayload.TYPE, (payload, context) -> {
            long now = context.client().level != null ? context.client().level.getGameTime() : 0L;
            ClientState.setCaged(payload.caged(), now);
        });

        ClientPlayNetworking.registerGlobalReceiver(SlaveStateSyncS2CPayload.TYPE, (payload, context) ->
                ClientState.setCaptive(payload.stateOrdinal(), payload.escapeProgress(), payload.freedomProgress()));

        // Panneau de gestion : ouverture ET rafraîchissement après chaque action
        ClientPlayNetworking.registerGlobalReceiver(OpenScepterMenuS2CPayload.TYPE, (payload, context) ->
                context.client().setScreen(new ScepterManageScreen(payload.snapshot())));

        ClientPlayNetworking.registerGlobalReceiver(ScepterDashboardS2CPayload.TYPE, (payload, context) ->
                context.client().setScreen(new ScepterDashboardScreen(payload.entries())));

        ClientPlayNetworking.registerGlobalReceiver(OpenGuardMenuS2CPayload.TYPE, (payload, context) ->
                context.client().setScreen(new GuardControlScreen(payload)));

        ClientPlayNetworking.registerGlobalReceiver(OpenPrisonerMenuS2CPayload.TYPE, (payload, context) ->
                context.client().setScreen(new PrisonerControlScreen(payload)));

        ClientPlayNetworking.registerGlobalReceiver(OpenWorkerMenuS2CPayload.TYPE, (payload, context) ->
                context.client().setScreen(new WorkerControlScreen(payload)));

        // Nettoyage à la déconnexion (changement de serveur/monde)
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientState.reset());
    }
}
