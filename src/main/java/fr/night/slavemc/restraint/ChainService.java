package fr.night.slavemc.restraint;

import fr.night.slavemc.SlaveMC;
import fr.night.slavemc.state.Anchor;
import fr.night.slavemc.state.CaptiveData;
import fr.night.slavemc.state.CaptiveStateManager;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Suivi forcé & laisse-retour :
 *  - FILE INDIENNE : les esclaves enchaînés (flags.chainedToOwner) suivent leur
 *    propriétaire ; l'ordre de la file est recalculé CHAQUE tick par distance au
 *    propriétaire (stateless : survit aux relogs/restarts sans rien persister).
 *    Traction par vélocité entre 4 blocs et maxDistance, téléportation au-delà.
 *  - ANCRE MAGNÉTITE : un esclave qui sort du rayon de son ancre y est rappelé.
 */
public final class ChainService {
    private ChainService() {
    }

    private static final double FOLLOW_START = 4.0D;
    private static final double PULL_STRENGTH = 0.35D;
    private static final int ANCHOR_CHECK_INTERVAL = 20;
    private static int anchorClock = 0;

    // ------------------------------------------------------------------
    // Enchaîner / détacher
    // ------------------------------------------------------------------

    public static void toggleChain(ServerPlayer owner, ServerPlayer captive) {
        CaptiveData data = CaptiveStateManager.get(captive);
        boolean nowChained = !data.flags().chainedToOwner();
        CaptiveStateManager.update(captive, d -> d.withFlags(d.flags()
                .withChainedToOwner(nowChained)
                .withItemsDisabled(nowChained))); // enchaîné = mains liées
        if (nowChained) {
            owner.displayClientMessage(Component.translatable("slavemc.message.chain_attached",
                    captive.getName()), true);
            captive.displayClientMessage(Component.translatable("slavemc.message.chain_attached_target",
                    owner.getName()), true);
            captive.level().playSound(null, captive.blockPosition(),
                    SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else {
            owner.displayClientMessage(Component.translatable("slavemc.message.chain_released",
                    captive.getName()), true);
            captive.displayClientMessage(Component.translatable("slavemc.message.chain_released_target"), true);
            captive.level().playSound(null, captive.blockPosition(),
                    SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
    }

    // ------------------------------------------------------------------
    // Ticks serveur
    // ------------------------------------------------------------------

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            followTick(server);
            if (++anchorClock >= ANCHOR_CHECK_INTERVAL) {
                anchorClock = 0;
                anchorTick(server);
            }
        });
    }

    private static void followTick(MinecraftServer server) {
        // Regroupe les enchaînés en ligne par propriétaire
        Map<UUID, List<ServerPlayer>> byOwner = new HashMap<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            CaptiveData data = CaptiveStateManager.get(player);
            if (data.isEnslaved() && data.flags().chainedToOwner() && data.owner().isPresent()) {
                byOwner.computeIfAbsent(data.owner().get(), k -> new ArrayList<>()).add(player);
            }
        }
        for (Map.Entry<UUID, List<ServerPlayer>> entry : byOwner.entrySet()) {
            ServerPlayer owner = server.getPlayerList().getPlayer(entry.getKey());
            if (owner == null) {
                continue; // proprio hors ligne : pas de traction (l'ancre, elle, reste active)
            }
            List<ServerPlayer> line = entry.getValue();
            line.sort(Comparator.comparingDouble(p -> p.distanceToSqr(owner)));
            ServerPlayer ahead = owner; // le 1er suit le proprio, le 2e suit le 1er, etc.
            for (ServerPlayer member : line) {
                if (member.level() != ahead.level()) {
                    ahead = member;
                    continue;
                }
                double distance = member.distanceTo(ahead);
                double maxDistance = CaptiveStateManager.get(member).maxDistance();
                if (distance > maxDistance) {
                    member.teleportTo(ahead.getX(), ahead.getY(), ahead.getZ());
                    member.displayClientMessage(Component.translatable("slavemc.message.chain_yanked"), true);
                } else if (distance > FOLLOW_START) {
                    Vec3 pull = ahead.position().subtract(member.position()).normalize().scale(PULL_STRENGTH);
                    Vec3 motion = member.getDeltaMovement();
                    member.setDeltaMovement(pull.x, motion.y + (ahead.getY() > member.getY() + 0.5 ? 0.1 : 0.0), pull.z);
                    member.hurtMarked = true;
                }
                ahead = member;
            }
        }
    }

    private static void anchorTick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            CaptiveData data = CaptiveStateManager.get(player);
            if (!data.isEnslaved()) {
                continue;
            }
            Optional<Anchor> anchorOpt = data.anchor();
            if (anchorOpt.isEmpty()) {
                continue;
            }
            Anchor anchor = anchorOpt.get();
            if (!player.level().dimension().equals(anchor.dimension())) {
                continue; // changement de dimension : géré plus tard (P8 punition / TP retour)
            }
            if (!anchor.contains(player)) {
                player.teleportTo(anchor.center().getX() + 0.5D,
                        anchor.center().getY() + 1.0D,
                        anchor.center().getZ() + 0.5D);
                player.displayClientMessage(Component.translatable("slavemc.message.anchor_pulled"), true);
                player.level().playSound(null, player.blockPosition(),
                        SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 1.0F, 0.6F);
                SlaveMC.LOGGER.debug("[SlaveMC] {} rappelé à son ancre", player.getName().getString());
            }
        }
    }
}
