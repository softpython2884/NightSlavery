package fr.night.slavemc.net;

import fr.night.slavemc.SlaveMC;
import fr.night.slavemc.capture.EnslavementService;
import fr.night.slavemc.menu.SlaveInventoryMenu;
import fr.night.slavemc.net.payload.CaptiveSnapshot;
import fr.night.slavemc.net.payload.OpenScepterMenuS2CPayload;
import fr.night.slavemc.net.payload.ScepterActionC2SPayload;
import fr.night.slavemc.net.payload.ScepterDashboardS2CPayload;
import fr.night.slavemc.persistence.CaptiveRef;
import fr.night.slavemc.registry.ModBlocks;
import fr.night.slavemc.registry.ModGameRules;
import fr.night.slavemc.restraint.ChainService;
import fr.night.slavemc.restraint.ForcedEquipment;
import fr.night.slavemc.state.Anchor;
import fr.night.slavemc.state.CaptiveData;
import fr.night.slavemc.state.CaptiveStateManager;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Côté serveur du sceptre : validation systématique (propriété réelle lue dans
 * l'état, proximité ≤ 16 blocs, valeurs clampées) puis exécution + re-synchro.
 * Le serveur ne fait JAMAIS confiance au client.
 */
public final class ScepterServerHandler {
    private ScepterServerHandler() {
    }

    private static final double MAX_ACTION_DISTANCE = 16.0D;

    public static void handle(ScepterActionC2SPayload payload, ServerPlayer owner) {
        MinecraftServer server = owner.level().getServer();
        ServerPlayer target = server.getPlayerList().getPlayer(payload.target());
        if (target == null) {
            owner.displayClientMessage(Component.translatable("slavemc.message.target_offline"), true);
            return;
        }
        // Autorité : il faut posséder la cible, et être raisonnablement proche
        if (!CaptiveStateManager.isCaptive(target) || !CaptiveStateManager.isOwnedBy(target, owner)) {
            owner.displayClientMessage(Component.translatable("slavemc.message.not_your_slave"), true);
            return;
        }
        if (owner.distanceTo(target) > MAX_ACTION_DISTANCE
                && payload.action() != ScepterActionC2SPayload.Action.REFRESH) {
            owner.displayClientMessage(Component.translatable("slavemc.message.too_far"), true);
            return;
        }

        switch (payload.action()) {
            case TOGGLE_BOULET -> CaptiveStateManager.update(target,
                    d -> d.withFlags(d.flags().withBouletOn(!d.flags().bouletOn())));
            case TOGGLE_WEAPONS -> CaptiveStateManager.update(target,
                    d -> d.withFlags(d.flags().withWeaponsAllowed(!d.flags().weaponsAllowed())));
            case TOGGLE_HEAVY_BOULET -> {
                if (CaptiveStateManager.get(target).flags().heavyBoulet()) {
                    CaptiveStateManager.update(target, d -> d.withFlags(d.flags().withHeavyBoulet(false)));
                } else if (consumeIron(owner, 2)) {
                    CaptiveStateManager.update(target, d -> d.withFlags(d.flags().withHeavyBoulet(true)));
                    owner.displayClientMessage(Component.translatable("slavemc.message.heavy_boulet_on"), true);
                } else {
                    owner.displayClientMessage(Component.translatable("slavemc.message.heavy_boulet_need_iron"), true);
                }
            }
            case TOGGLE_CHAIN -> ChainService.toggleChain(owner, target);
            case SET_MAX_DISTANCE -> {
                int clamped = Math.max(4, Math.min(100000, payload.value()));
                CaptiveStateManager.update(target, d -> d.withMaxDistance(clamped));
            }
            case SET_ANCHOR_HERE -> {
                BlockPos below = owner.blockPosition().below();
                ServerLevel level = (ServerLevel) owner.level();
                if (!level.getBlockState(below).is(ModBlocks.MAGNETITE)) {
                    owner.displayClientMessage(Component.translatable("slavemc.message.stand_on_magnetite"), true);
                    break;
                }
                int radius = level.getGameRules().get(ModGameRules.ANCHOR_RADIUS_DEFAULT);
                CaptiveStateManager.update(target, d -> d.withAnchor(Optional.of(
                        new Anchor(level.dimension(), below.immutable(), radius))));
                target.displayClientMessage(Component.translatable("slavemc.message.anchor_set_target"), false);
            }
            case CLEAR_ANCHOR -> CaptiveStateManager.update(target, d -> d.withAnchor(Optional.empty()));
            case OPEN_INVENTORY -> {
                owner.openMenu(new SimpleMenuProvider(
                        (id, inv, p) -> new SlaveInventoryMenu(id, inv, target),
                        Component.translatable("slavemc.menu.slave_inventory", target.getName())));
                return; // le conteneur remplace l'écran : pas de re-sync du panneau
            }
            case FREE -> {
                EnslavementService.liberate(target, Component.translatable("slavemc.message.freed_by",
                        owner.getName()));
                owner.displayClientMessage(Component.translatable("slavemc.message.freed_owner",
                        target.getName()), false);
                return; // plus captif : on ne rouvre pas le panneau
            }
            case IMPRISON -> {
                fr.night.slavemc.capture.PlayerPrison.imprison(target, owner.getUUID());
                target.displayClientMessage(Component.translatable("slavemc.message.imprisoned_target",
                        owner.getName()), false);
            }
            case MAKE_SLAVE -> {
                CaptiveStateManager.enslave(target, owner.getUUID());
                if (!ForcedEquipment.isLocked(target.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST))) {
                    ForcedEquipment.apply(target);
                }
                target.displayClientMessage(Component.translatable("slavemc.message.enslave_target",
                        owner.getName()), false);
            }
            case ORDER_FREE -> {
                target.setAttached(fr.night.slavemc.registry.ModAttachments.SLAVE_ORDER,
                        fr.night.slavemc.state.SlaveOrder.FREE);
                owner.displayClientMessage(Component.translatable("slavemc.message.order_free", target.getName()), true);
            }
            case ORDER_HEEL -> {
                target.setAttached(fr.night.slavemc.registry.ModAttachments.SLAVE_ORDER,
                        fr.night.slavemc.state.SlaveOrder.heel());
                owner.displayClientMessage(Component.translatable("slavemc.message.order_heel", target.getName()), true);
            }
            case ORDER_STAY -> {
                target.setAttached(fr.night.slavemc.registry.ModAttachments.SLAVE_ORDER,
                        fr.night.slavemc.state.SlaveOrder.stay(target.blockPosition()));
                owner.displayClientMessage(Component.translatable("slavemc.message.order_stay", target.getName()), true);
            }
            case REFRESH -> {
                // rien : on retombe sur la re-synchro ci-dessous
            }
        }
        sendSnapshot(owner, target);
    }

    /** Consomme {@code amount} lingots de fer dans l'inventaire du joueur. false si pas assez. */
    private static boolean consumeIron(ServerPlayer owner, int amount) {
        var inv = owner.getInventory();
        int found = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(Items.IRON_INGOT)) {
                found += inv.getItem(i).getCount();
            }
        }
        if (found < amount) {
            return false;
        }
        int remaining = amount;
        for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
            var s = inv.getItem(i);
            if (s.is(Items.IRON_INGOT)) {
                int take = Math.min(remaining, s.getCount());
                s.shrink(take);
                remaining -= take;
            }
        }
        return true;
    }

    /** (Re)envoie le panneau de gestion au propriétaire. */
    public static void sendSnapshot(ServerPlayer owner, ServerPlayer captive) {
        CaptiveData data = CaptiveStateManager.get(captive);
        ServerPlayNetworking.send(owner, new OpenScepterMenuS2CPayload(CaptiveSnapshot.of(captive, data)));
    }

    /** Construit et envoie le tableau de bord (tous les captifs du joueur). */
    public static void sendDashboard(ServerPlayer owner) {
        MinecraftServer server = owner.level().getServer();
        List<ScepterDashboardS2CPayload.Entry> entries = new ArrayList<>();
        for (CaptiveRef ref : fr.night.slavemc.persistence.SlaveRegistryState.get(server)
                .getCaptivesOf(owner.getUUID())) {
            ServerPlayer online = ref.isPlayer() ? server.getPlayerList().getPlayer(ref.id()) : null;
            byte state = 0;
            if (online != null) {
                state = (byte) CaptiveStateManager.get(online).state().ordinal();
            }
            entries.add(new ScepterDashboardS2CPayload.Entry(
                    ref.id(), ref.lastName(), state, ref.isPlayer(), online != null));
        }
        ServerPlayNetworking.send(owner, new ScepterDashboardS2CPayload(entries));
        SlaveMC.LOGGER.debug("[SlaveMC] Dashboard envoyé à {} ({} captifs)",
                owner.getName().getString(), entries.size());
    }
}
