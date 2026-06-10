package fr.night.slavemc.event;

import fr.night.slavemc.capture.EnslavementService;
import fr.night.slavemc.state.CaptiveData;
import fr.night.slavemc.state.CaptiveStateManager;
import fr.night.slavemc.state.Objective;
import fr.night.slavemc.state.ObjectiveType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Suivi des objectifs des esclaves : casse de blocs et kills incrémentent les
 * objectifs correspondants ; chaque objectif complété fait avancer la piste de
 * LIBERTÉ (100/total points) ; à 100, l'esclave est AFFRANCHI automatiquement.
 * (PICKUP_ITEM / PLACE_BLOCK : v2.)
 */
public final class ObjectiveTracker {
    private ObjectiveTracker() {
    }

    public static void register() {
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                advance(sp, ObjectiveType.BREAK_BLOCK, BuiltInRegistries.BLOCK.getKey(state.getBlock()), state);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (damageSource.getEntity() instanceof ServerPlayer killer) {
                advance(killer, ObjectiveType.KILL_ENTITY, BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()), null);
            }
        });
    }

    private static void advance(ServerPlayer player, ObjectiveType type, Identifier target,
                                net.minecraft.world.level.block.state.BlockState state) {
        CaptiveData data = CaptiveStateManager.get(player);
        if (!data.isEnslaved() || data.objectives().isEmpty()) {
            return;
        }
        boolean changed = false;
        int completedNow = 0;
        List<Objective> updated = new ArrayList<>(data.objectives().size());
        for (Objective objective : data.objectives()) {
            if (objective.matches(type, target, state)) {
                Objective progressed = objective.withProgress(1);
                updated.add(progressed);
                changed = true;
                if (progressed.isComplete()) {
                    completedNow++;
                    player.displayClientMessage(Component.translatable("slavemc.message.objective_done",
                            progressed.label()), false);
                } else if (progressed.current() % 10 == 0) {
                    player.displayClientMessage(Component.translatable("slavemc.message.objective_progress",
                            progressed.current(), progressed.required()), true);
                }
            } else {
                updated.add(objective);
            }
        }
        if (!changed) {
            return;
        }
        int total = Math.max(1, updated.size());
        int freedomGain = completedNow * Math.max(1, (int) Math.ceil(100.0 / total));
        Optional<UUID> ownerId = data.owner();
        CaptiveData after = CaptiveStateManager.update(player, d -> d
                .withObjectives(updated)
                .withFreedomProgress(Math.min(100, d.freedomProgress() + freedomGain)));

        if (after.freedomProgress() >= 100) {
            // Affranchissement : la liberté se gagne par le travail.
            EnslavementService.liberate(player, Component.translatable("slavemc.message.freedom_earned"));
            ownerId.map(id -> player.level().getServer().getPlayerList().getPlayer(id))
                    .ifPresent(owner -> owner.displayClientMessage(
                            Component.translatable("slavemc.message.freedom_earned_owner", player.getName()), false));
        }
    }
}
