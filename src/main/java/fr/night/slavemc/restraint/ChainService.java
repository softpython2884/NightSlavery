package fr.night.slavemc.restraint;

import fr.night.slavemc.SlaveMC;
import fr.night.slavemc.state.Anchor;
import fr.night.slavemc.state.CaptiveData;
import fr.night.slavemc.state.CaptiveStateManager;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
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
    /** Au-delà de cette marge hors zone, on téléporte sur la frontière (anti-perle/blink). */
    private static final double ANCHOR_HARD_TP_MARGIN = 6.0D;
    /** Cadence d'affichage de la « laisse » de particules (tous les N ticks). */
    private static final int LINK_PARTICLE_INTERVAL = 6;
    private static int linkClock = 0;

    // ------------------------------------------------------------------
    // Enchaîner / détacher
    // ------------------------------------------------------------------

    public static void toggleChain(ServerPlayer owner, ServerPlayer captive) {
        CaptiveData data = CaptiveStateManager.get(captive);
        boolean nowChained = !data.flags().chainedToOwner();
        CaptiveStateManager.update(captive, d -> d.withFlags(d.flags()
                .withChainedToOwner(nowChained)
                .withItemsDisabled(nowChained))); // enchaîné = mains liées
        ForcedEquipment.setHandsManacled(captive, nowChained); // bracelet visible dans les 2 mains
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
            anchorTick(server);
        });
    }

    private static void followTick(MinecraftServer server) {
        boolean showLink = (++linkClock % LINK_PARTICLE_INTERVAL) == 0;
        // Regroupe les enchaînés en ligne par propriétaire
        Map<UUID, List<ServerPlayer>> byOwner = new HashMap<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            CaptiveData data = CaptiveStateManager.get(player);
            if (data.isCaptive() && data.flags().chainedToOwner() && data.owner().isPresent()) {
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
                if (showLink && member.level() instanceof ServerLevel serverLevel) {
                    drawChainLink(serverLevel, ahead, member);
                }
                ahead = member;
            }
        }
    }

    /** Trace une « laisse » de fumée grise entre deux entités enchaînées (serveur, fiable). */
    private static void drawChainLink(ServerLevel level, Entity from, Entity to) {
        Vec3 a = from.position().add(0.0D, from.getBbHeight() * 0.5D, 0.0D);
        Vec3 b = to.position().add(0.0D, to.getBbHeight() * 0.5D, 0.0D);
        double dist = a.distanceTo(b);
        int points = Math.max(2, Math.min(20, (int) (dist * 2.0D)));
        for (int i = 1; i < points; i++) {
            double t = (double) i / points;
            level.sendParticles(ParticleTypes.SMOKE,
                    a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.z + (b.z - a.z) * t,
                    1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    /**
     * Laisse-retour d'ancre : un esclave qui FRANCHIT le rayon est REPOUSSÉ vers le
     * centre (vélocité, pas de TP brutal) — comme un mur élastique. TP de sécurité
     * seulement s'il passe largement la frontière (perle de l'ender, etc.).
     */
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
                continue;
            }
            double cx = anchor.center().getX() + 0.5D;
            double cz = anchor.center().getZ() + 0.5D;
            double dx = player.getX() - cx;
            double dz = player.getZ() - cz;
            double horiz = Math.sqrt(dx * dx + dz * dz);
            int radius = anchor.radius();
            if (horiz <= radius || horiz < 1.0E-4) {
                continue;
            }
            double overshoot = horiz - radius;
            if (overshoot > ANCHOR_HARD_TP_MARGIN) {
                // Trop loin (téléport/perle) : on le replace pile sur la frontière.
                double scale = radius / horiz;
                player.teleportTo(cx + dx * scale, player.getY(), cz + dz * scale);
            } else {
                // Repoussement élastique vers le centre.
                Vec3 inward = new Vec3(-dx, 0.0D, -dz).normalize();
                double strength = Math.min(0.5D, 0.12D + overshoot * 0.08D);
                Vec3 motion = player.getDeltaMovement();
                player.setDeltaMovement(inward.x * strength, motion.y, inward.z * strength);
                player.hurtMarked = true;
            }
            if (player.tickCount % 20 == 0) {
                player.displayClientMessage(Component.translatable("slavemc.message.anchor_pulled"), true);
                player.level().playSound(null, player.blockPosition(),
                        SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.6F, 0.7F);
            }
        }
    }
}
