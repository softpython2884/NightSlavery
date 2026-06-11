package fr.night.slavemc.entity.goal;

import fr.night.slavemc.entity.ai.JobAccess;
import fr.night.slavemc.entity.data.VillagerJobData;
import fr.night.slavemc.entity.data.WorkerStatus;
import fr.night.slavemc.state.CaptiveStateManager;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.npc.villager.Villager;

import java.util.EnumSet;

/**
 * RÉBELLION : un ouvrier AFFAMÉ (énergie à 0, donc négligé — aucun coffre de
 * ravitaillement) finit, au bout d'un moment, par se RÉVOLTER : il brise ses
 * chaînes (libéré), gagne de la Vitesse et S'ENFUIT ; le maître est prévenu.
 * À lui de le rattraper (matraque → re-capture) = la « chasse ».
 * Goal sans flag : il ne fait que compter puis déclencher.
 */
public class RebellionGoal extends Goal {
    private static final int WARN_AT_TICKS = 600;    // ~30 s d'affamement → avertissement
    private static final int REBEL_AT_TICKS = 1800;  // ~90 s → révolte

    private final Villager villager;
    private int starvingTicks = 0;
    private boolean warned = false;

    public RebellionGoal(Villager villager) {
        this.villager = villager;
        this.setFlags(EnumSet.noneOf(Goal.Flag.class));
    }

    private boolean starving() {
        VillagerJobData d = JobAccess.getOrNone(villager);
        return d.isWorker() && d.status() == WorkerStatus.STARVING && CaptiveStateManager.isEnslaved(villager);
    }

    @Override
    public boolean canUse() {
        return starving();
    }

    @Override
    public boolean canContinueToUse() {
        return starving();
    }

    @Override
    public void start() {
        starvingTicks = 0;
        warned = false;
    }

    @Override
    public void tick() {
        starvingTicks++;
        if (!warned && starvingTicks >= WARN_AT_TICKS) {
            warned = true;
            owner().ifPresent(o -> o.displayClientMessage(
                    Component.translatable("slavemc.message.slave_starving", villager.getName()), false));
        }
        if (starvingTicks >= REBEL_AT_TICKS) {
            rebel();
            starvingTicks = 0;
        }
    }

    private java.util.Optional<ServerPlayer> owner() {
        if (!(villager.level() instanceof ServerLevel level) || level.getServer() == null) {
            return java.util.Optional.empty();
        }
        return CaptiveStateManager.get(villager).owner().map(level.getServer().getPlayerList()::getPlayer);
    }

    private void rebel() {
        if (!(villager.level() instanceof ServerLevel level)) {
            return;
        }
        java.util.Optional<ServerPlayer> owner = owner();
        CaptiveStateManager.free(villager);              // brise ses chaînes
        JobAccess.set(villager, VillagerJobData.NONE);   // redevient un villageois libre
        villager.setCustomName(null);
        villager.setCustomNameVisible(false);
        villager.addEffect(new MobEffectInstance(MobEffects.SPEED, 300, 1, true, false)); // s'enfuit vite
        level.sendParticles(ParticleTypes.ANGRY_VILLAGER, villager.getX(), villager.getEyeY() + 0.45,
                villager.getZ(), 16, 0.4, 0.3, 0.4, 0.0);
        level.playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1.3F, 0.7F);
        owner.ifPresent(o -> o.displayClientMessage(
                Component.translatable("slavemc.message.slave_rebelled", villager.getName()), false));
    }
}
