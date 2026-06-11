package fr.night.slavemc.restraint;

import fr.night.slavemc.registry.ModAttachments;
import fr.night.slavemc.state.CaptiveData;
import fr.night.slavemc.state.CaptiveStateManager;
import fr.night.slavemc.state.SlaveOrder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Fait RESPECTER les ordres d'un esclave (sceptre) avec une discipline GRADUÉE
 * s'il désobéit/traîne (vérif toutes les secondes) :
 *   1er manquement = avertissement (message + particules de colère) ;
 *   2e = Lenteur II + Faiblesse ; 3e+ = + Poison (châtiment, NON létal) + son.
 * Le compteur retombe à 0 dès que l'esclave obéit de nouveau.
 */
public final class OrderEnforcer {
    private OrderEnforcer() {
    }

    private static final int CHECK_INTERVAL_TICKS = 20;
    private static final double HEEL_RANGE = 14.0D;
    private static final double STAY_RANGE = 7.0D;

    private static int clock = 0;
    private static final Map<UUID, Integer> STRIKES = new HashMap<>();

    public static void tick(MinecraftServer server) {
        if (++clock < CHECK_INTERVAL_TICKS) {
            return;
        }
        clock = 0;
        for (ServerPlayer slave : server.getPlayerList().getPlayers()) {
            CaptiveData data = CaptiveStateManager.get(slave);
            if (!data.isEnslaved()) {
                STRIKES.remove(slave.getUUID());
                continue;
            }
            SlaveOrder order = slave.getAttachedOrCreate(ModAttachments.SLAVE_ORDER);
            if (!isDisobeying(server, slave, data, order)) {
                STRIKES.remove(slave.getUUID());
                continue;
            }
            discipline(slave, order);
        }
    }

    private static boolean isDisobeying(MinecraftServer server, ServerPlayer slave, CaptiveData data, SlaveOrder order) {
        switch (order.type()) {
            case HEEL -> {
                ServerPlayer owner = data.owner().map(server.getPlayerList()::getPlayer).orElse(null);
                return owner != null && owner.level() == slave.level() && slave.distanceTo(owner) > HEEL_RANGE;
            }
            case STAY -> {
                BlockPos p = order.stayPos().orElse(null);
                return p != null
                        && slave.distanceToSqr(p.getX() + 0.5, p.getY(), p.getZ() + 0.5) > STAY_RANGE * STAY_RANGE;
            }
            default -> {
                return false;
            }
        }
    }

    private static void discipline(ServerPlayer slave, SlaveOrder order) {
        int strikes = STRIKES.merge(slave.getUUID(), 1, Integer::sum);
        slave.displayClientMessage(Component.translatable(order.type() == SlaveOrder.Type.HEEL
                ? "slavemc.message.order_heel_violation"
                : "slavemc.message.order_stay_violation"), true);
        if (slave.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER,
                    slave.getX(), slave.getEyeY() + 0.35, slave.getZ(), 5, 0.3, 0.2, 0.3, 0.0);
        }
        if (strikes >= 2) {
            slave.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 70, 1, true, false));
            slave.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 70, 0, true, false));
        }
        if (strikes >= 3) {
            slave.addEffect(new MobEffectInstance(MobEffects.POISON, 50, 0, true, false)); // châtiment non létal
            if (slave.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.CRIT, slave.getX(), slave.getEyeY(), slave.getZ(),
                        8, 0.3, 0.3, 0.3, 0.12);
                level.playSound(null, slave.blockPosition(), SoundEvents.PLAYER_ATTACK_WEAK,
                        SoundSource.PLAYERS, 0.8F, 1.2F);
            }
        }
    }
}
