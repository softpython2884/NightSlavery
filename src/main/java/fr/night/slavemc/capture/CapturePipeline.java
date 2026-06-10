package fr.night.slavemc.capture;

import fr.night.slavemc.SlaveMC;
import fr.night.slavemc.registry.ModBlocks;
import fr.night.slavemc.registry.ModGameRules;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Machine à états de la capture d'un JOUEUR :
 *   K.O. → chaînes d'esclave posées (pending) → maintenu près d'une CAGE pendant
 *   N secondes (gamerule slavemc:cage_capture_seconds) → asservissement.
 * Le timer se RÉINITIALISE si la cible s'éloigne de la cage. La capture expire
 * après 5 min sans aboutir. Tout est en mémoire serveur (rien à persister :
 * une déco du captif annule la tentative, c'est voulu).
 */
public final class CapturePipeline {
    private CapturePipeline() {
    }

    private static final long EXPIRE_TICKS = 5L * 60L * 20L;

    private static final class Pending {
        final UUID owner;
        final long startedTick;
        long cageEnteredTick = -1L;
        boolean fatigueApplied = false;

        Pending(UUID owner, long startedTick) {
            this.owner = owner;
            this.startedTick = startedTick;
        }
    }

    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    public static boolean isPending(ServerPlayer target) {
        return PENDING.containsKey(target.getUUID());
    }

    /** Démarre une tentative de capture (appelé par SlaveChainsItem sur un joueur K.O.). */
    public static void beginPending(ServerPlayer owner, ServerPlayer target) {
        PENDING.put(target.getUUID(), new Pending(owner.getUUID(), target.level().getGameTime()));
        target.displayClientMessage(Component.translatable("slavemc.message.chained_target",
                owner.getName()), false);
        owner.displayClientMessage(Component.translatable("slavemc.message.chained_owner",
                target.getName()), false);
        SlaveMC.LOGGER.info("[SlaveMC] {} enchaîne {} (capture en attente)",
                owner.getName().getString(), target.getName().getString());
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(CapturePipeline::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                PENDING.remove(handler.getPlayer().getUUID()));
    }

    private static void tick(MinecraftServer server) {
        if (PENDING.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Pending>> it = PENDING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Pending> entry = it.next();
            ServerPlayer target = server.getPlayerList().getPlayer(entry.getKey());
            Pending pending = entry.getValue();
            if (target == null) {
                it.remove();
                continue;
            }
            long now = target.level().getGameTime();

            // Expiration de la tentative
            if (now - pending.startedTick > EXPIRE_TICKS) {
                it.remove();
                notifyOwner(server, pending.owner, Component.translatable("slavemc.message.capture_expired",
                        target.getName()));
                continue;
            }

            // Entravé : lenteur lourde en continu pendant toute la tentative
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1, true, false));

            if (isNearCage(target)) {
                if (pending.cageEnteredTick < 0) {
                    pending.cageEnteredTick = now;
                    if (!pending.fatigueApplied) {
                        // Fatigue de minage 2 min à l'entrée en cage
                        target.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 2400, 1, true, false));
                        pending.fatigueApplied = true;
                    }
                }
                int requiredTicks = target.level().getGameRules().get(ModGameRules.CAGE_CAPTURE_SECONDS) * 20;
                long progress = now - pending.cageEnteredTick;
                if (progress >= requiredTicks) {
                    it.remove();
                    EnslavementService.enslave(server, pending.owner, target);
                    continue;
                }
                if (progress % 20 == 0) {
                    long remaining = (requiredTicks - progress) / 20;
                    target.displayClientMessage(Component.translatable("slavemc.message.capture_progress_target",
                            remaining), true);
                    ServerPlayer owner = server.getPlayerList().getPlayer(pending.owner);
                    if (owner != null) {
                        owner.displayClientMessage(Component.translatable("slavemc.message.capture_progress_owner",
                                target.getName(), remaining), true);
                    }
                }
            } else if (pending.cageEnteredTick >= 0) {
                pending.cageEnteredTick = -1L;
                target.displayClientMessage(Component.translatable("slavemc.message.capture_interrupted"), true);
                notifyOwner(server, pending.owner, Component.translatable("slavemc.message.capture_interrupted_owner",
                        target.getName()));
            }
        }
    }

    /** La cible est-elle au contact d'une cage ? (≥1 bloc de cage dans le cube 3×3×3 autour des pieds) */
    private static boolean isNearCage(ServerPlayer target) {
        BlockPos feet = target.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-1, -1, -1), feet.offset(1, 1, 1))) {
            if (target.level().getBlockState(pos).is(ModBlocks.CAGE)) {
                return true;
            }
        }
        return false;
    }

    private static void notifyOwner(MinecraftServer server, UUID ownerId, Component message) {
        ServerPlayer owner = server.getPlayerList().getPlayer(ownerId);
        if (owner != null) {
            owner.displayClientMessage(message, false);
        }
    }
}
