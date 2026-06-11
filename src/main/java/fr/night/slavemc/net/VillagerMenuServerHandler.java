package fr.night.slavemc.net;

import fr.night.slavemc.entity.ai.ContainerHelper;
import fr.night.slavemc.entity.ai.JobAccess;
import fr.night.slavemc.entity.data.GuardMode;
import fr.night.slavemc.entity.data.TaskConfig;
import fr.night.slavemc.entity.data.VillagerJobData;
import fr.night.slavemc.entity.data.WorkPreset;
import fr.night.slavemc.net.payload.GuardActionC2SPayload;
import fr.night.slavemc.net.payload.OpenGuardMenuS2CPayload;
import fr.night.slavemc.net.payload.OpenPrisonerMenuS2CPayload;
import fr.night.slavemc.net.payload.OpenWorkerMenuS2CPayload;
import fr.night.slavemc.net.payload.PrisonerActionC2SPayload;
import fr.night.slavemc.net.payload.WorkerActionC2SPayload;
import fr.night.slavemc.registry.ModBlocks;
import fr.night.slavemc.registry.ModGameRules;
import fr.night.slavemc.state.Anchor;
import fr.night.slavemc.state.CaptiveStateManager;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.Villager;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Côté serveur des panneaux de contrôle des villageois. Toujours : la cible doit
 * être un villageois possédé par l'émetteur, à portée raisonnable. Le sceptre
 * route vers le bon panneau selon le rôle.
 */
public final class VillagerMenuServerHandler {
    private VillagerMenuServerHandler() {
    }

    private static final double MAX_DISTANCE = 16.0D;
    private static final int MAX_WAYPOINTS = 16;

    /** Le sceptre a cliqué un villageois : ouvre le panneau adapté au rôle. */
    public static void openPanel(ServerPlayer owner, Villager villager) {
        VillagerJobData data = JobAccess.getOrNone(villager);
        switch (data.role()) {
            case GUARD -> sendGuardPanel(owner, villager, data);
            case PRISONER -> sendPrisonerPanel(owner, villager, data);
            case WORKER -> sendWorkerPanel(owner, villager, data);
            default -> owner.displayClientMessage(Component.translatable("slavemc.message.not_managed_villager"), true);
        }
    }

    public static void sendGuardPanel(ServerPlayer owner, Villager villager, VillagerJobData data) {
        ServerPlayNetworking.send(owner, new OpenGuardMenuS2CPayload(
                villager.getId(),
                villager.getName().getString(),
                (byte) data.guardMode().ordinal(),
                data.waypoints().size(),
                data.patrolLoop()));
    }

    public static void handleGuardAction(GuardActionC2SPayload payload, ServerPlayer owner) {
        Entity entity = owner.level().getEntity(payload.entityId());
        if (!(entity instanceof Villager villager)) {
            return;
        }
        if (!CaptiveStateManager.isOwnedBy(villager, owner) || !JobAccess.getOrNone(villager).isGuard()) {
            owner.displayClientMessage(Component.translatable("slavemc.message.not_your_slave"), true);
            return;
        }
        if (owner.distanceTo(villager) > MAX_DISTANCE && payload.action() != GuardActionC2SPayload.Action.REFRESH) {
            owner.displayClientMessage(Component.translatable("slavemc.message.too_far"), true);
            return;
        }
        switch (payload.action()) {
            case CYCLE_MODE -> JobAccess.update(villager, d -> d.withGuardMode(d.guardMode().next()));
            case TOGGLE_LOOP -> JobAccess.update(villager, d -> d.withPatrolLoop(!d.patrolLoop()));
            case CLEAR_WAYPOINTS -> JobAccess.update(villager, d -> d.withWaypoints(List.of()));
            case ADD_WAYPOINT -> {
                VillagerJobData data = JobAccess.getOrNone(villager);
                if (data.waypoints().size() >= MAX_WAYPOINTS) {
                    owner.displayClientMessage(Component.translatable("slavemc.message.waypoints_full"), true);
                } else {
                    List<BlockPos> wps = new ArrayList<>(data.waypoints());
                    wps.add(owner.blockPosition());
                    JobAccess.update(villager, d -> d.withWaypoints(wps));
                    owner.displayClientMessage(Component.translatable("slavemc.message.waypoint_added",
                            wps.size()), true);
                }
            }
            case REFRESH -> {
            }
        }
        sendGuardPanel(owner, villager, JobAccess.getOrNone(villager));
    }

    // ------------------------------------------------------------------
    // Prisonnier
    // ------------------------------------------------------------------

    public static void sendPrisonerPanel(ServerPlayer owner, Villager villager, VillagerJobData data) {
        ServerPlayNetworking.send(owner, new OpenPrisonerMenuS2CPayload(
                villager.getId(),
                villager.getName().getString(),
                (byte) data.prisonMode().ordinal(),
                data.posterTier(),
                data.prisonOutputPos().isPresent()));
    }

    public static void handlePrisonerAction(PrisonerActionC2SPayload payload, ServerPlayer owner) {
        Entity entity = owner.level().getEntity(payload.entityId());
        if (!(entity instanceof Villager villager)) {
            return;
        }
        if (!CaptiveStateManager.isOwnedBy(villager, owner) || !JobAccess.getOrNone(villager).isPrisoner()) {
            owner.displayClientMessage(Component.translatable("slavemc.message.not_your_slave"), true);
            return;
        }
        if (owner.distanceTo(villager) > MAX_DISTANCE && payload.action() != PrisonerActionC2SPayload.Action.REFRESH) {
            owner.displayClientMessage(Component.translatable("slavemc.message.too_far"), true);
            return;
        }
        switch (payload.action()) {
            case CYCLE_MODE -> JobAccess.update(villager, d -> d.withPrisonMode(d.prisonMode().next()));
            case CLEAR_OUTPUT -> JobAccess.update(villager, d -> d.withPrisonOutputPos(Optional.empty()));
            case SET_OUTPUT -> {
                Optional<BlockPos> chest = nearestContainer(owner, 5);
                if (chest.isEmpty()) {
                    owner.displayClientMessage(Component.translatable("slavemc.message.no_chest_nearby"), true);
                } else {
                    JobAccess.update(villager, d -> d.withPrisonOutputPos(chest));
                    owner.displayClientMessage(Component.translatable("slavemc.message.output_set",
                            chest.get().toShortString()), true);
                }
            }
            case REFRESH -> {
            }
        }
        sendPrisonerPanel(owner, villager, JobAccess.getOrNone(villager));
    }

    // ------------------------------------------------------------------
    // Ouvrier
    // ------------------------------------------------------------------

    public static void sendWorkerPanel(ServerPlayer owner, Villager villager, VillagerJobData data) {
        var captive = CaptiveStateManager.get(villager);
        int radius = captive.anchor().map(Anchor::radius)
                .orElseGet(() -> ((ServerLevel) owner.level()).getGameRules().get(ModGameRules.ANCHOR_RADIUS_DEFAULT));
        ServerPlayNetworking.send(owner, new OpenWorkerMenuS2CPayload(
                villager.getId(),
                villager.getName().getString(),
                (byte) WorkPreset.from(data.taskType(), data.taskConfig().targetBlocks()).ordinal(),
                data.energy(),
                (byte) data.status().ordinal(),
                data.depositChests().size(),
                data.supplyChests().size(),
                radius,
                captive.anchor().isPresent()));
    }

    public static void handleWorkerAction(WorkerActionC2SPayload payload, ServerPlayer owner) {
        Entity entity = owner.level().getEntity(payload.entityId());
        if (!(entity instanceof Villager villager)) {
            return;
        }
        if (!CaptiveStateManager.isOwnedBy(villager, owner) || !JobAccess.getOrNone(villager).isWorker()) {
            owner.displayClientMessage(Component.translatable("slavemc.message.not_your_slave"), true);
            return;
        }
        if (owner.distanceTo(villager) > MAX_DISTANCE && payload.action() != WorkerActionC2SPayload.Action.REFRESH) {
            owner.displayClientMessage(Component.translatable("slavemc.message.too_far"), true);
            return;
        }
        ServerLevel level = (ServerLevel) owner.level();
        switch (payload.action()) {
            case SET_ANCHOR_HERE -> {
                BlockPos below = owner.blockPosition().below();
                if (!level.getBlockState(below).is(ModBlocks.MAGNETITE)) {
                    owner.displayClientMessage(Component.translatable("slavemc.message.stand_on_magnetite"), true);
                } else {
                    int radius = level.getGameRules().get(ModGameRules.ANCHOR_RADIUS_DEFAULT);
                    CaptiveStateManager.update(villager, d -> d.withAnchor(
                            Optional.of(new Anchor(level.dimension(), below.immutable(), radius))));
                    owner.displayClientMessage(Component.translatable("slavemc.message.anchor_set_target"), true);
                }
            }
            case SET_RADIUS -> {
                int r = Math.max(4, Math.min(128, payload.value()));
                CaptiveStateManager.update(villager, d -> d.withAnchor(d.anchor().map(a -> a.withRadius(r))));
            }
            case CYCLE_TASK -> {
                VillagerJobData jd = JobAccess.getOrNone(villager);
                WorkPreset next = WorkPreset.from(jd.taskType(), jd.taskConfig().targetBlocks()).next();
                JobAccess.update(villager, d -> d.withTaskType(next.task).withTaskConfig(new TaskConfig(
                        next.targets, d.taskConfig().replant(), d.taskConfig().minY(),
                        d.taskConfig().maxY(), d.taskConfig().toolTier())));
            }
            case ADD_DEPOSIT -> addChest(owner, villager, true);
            case ADD_SUPPLY -> addChest(owner, villager, false);
            case CLEAR_DEPOSIT -> JobAccess.update(villager, d -> d.withDepositChests(List.of()));
            case CLEAR_SUPPLY -> JobAccess.update(villager, d -> d.withSupplyChests(List.of()));
            case ORDER_FREE -> {
                villager.setAttached(fr.night.slavemc.registry.ModAttachments.SLAVE_ORDER,
                        fr.night.slavemc.state.SlaveOrder.FREE);
                owner.displayClientMessage(Component.translatable("slavemc.message.order_free", villager.getName()), true);
            }
            case ORDER_HEEL -> {
                villager.setAttached(fr.night.slavemc.registry.ModAttachments.SLAVE_ORDER,
                        fr.night.slavemc.state.SlaveOrder.heel());
                owner.displayClientMessage(Component.translatable("slavemc.message.order_heel", villager.getName()), true);
            }
            case ORDER_STAY -> {
                villager.setAttached(fr.night.slavemc.registry.ModAttachments.SLAVE_ORDER,
                        fr.night.slavemc.state.SlaveOrder.stay(villager.blockPosition()));
                owner.displayClientMessage(Component.translatable("slavemc.message.order_stay", villager.getName()), true);
            }
            case REFRESH -> {
            }
        }
        sendWorkerPanel(owner, villager, JobAccess.getOrNone(villager));
    }

    private static void addChest(ServerPlayer owner, Villager villager, boolean deposit) {
        Optional<BlockPos> chest = ContainerHelper.nearestContainer(owner.level(), owner.blockPosition(), 5);
        if (chest.isEmpty()) {
            owner.displayClientMessage(Component.translatable("slavemc.message.no_chest_nearby"), true);
            return;
        }
        VillagerJobData data = JobAccess.getOrNone(villager);
        List<BlockPos> list = new ArrayList<>(deposit ? data.depositChests() : data.supplyChests());
        if (list.size() >= 8) {
            owner.displayClientMessage(Component.translatable("slavemc.message.chests_full"), true);
            return;
        }
        if (!list.contains(chest.get())) {
            list.add(chest.get());
            JobAccess.update(villager, d -> deposit ? d.withDepositChests(list) : d.withSupplyChests(list));
            owner.displayClientMessage(Component.translatable(
                    deposit ? "slavemc.message.deposit_added" : "slavemc.message.supply_added", list.size()), true);
        }
    }

    /** Cherche le conteneur le plus proche autour du joueur. */
    private static Optional<BlockPos> nearestContainer(ServerPlayer owner, int range) {
        BlockPos center = owner.blockPosition();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-range, -range, -range),
                center.offset(range, range, range))) {
            if (ContainerHelper.isContainer(owner.level(), pos)) {
                double d = center.distSqr(pos);
                if (d < bestDist) {
                    bestDist = d;
                    best = pos.immutable();
                }
            }
        }
        return Optional.ofNullable(best);
    }
}
