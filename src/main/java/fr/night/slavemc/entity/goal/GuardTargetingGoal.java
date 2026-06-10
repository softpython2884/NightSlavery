package fr.night.slavemc.entity.goal;

import fr.night.slavemc.entity.ai.JobAccess;
import fr.night.slavemc.entity.ai.JobTuning;
import fr.night.slavemc.entity.data.GuardMode;
import fr.night.slavemc.entity.data.VillagerJobData;
import fr.night.slavemc.state.CaptiveStateManager;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/**
 * Sélection de cible du garde selon son mode :
 *  - STAY_IMMOBILE : ne riposte qu'au contact immédiat (≤4 m) ;
 *  - RETALIATE     : qui frappe le garde OU son propriétaire ;
 *  - ATTACK_HOSTILES : + traque les monstres dans la zone.
 * Ne cible JAMAIS le propriétaire ni un autre garde du même maître. Lâche la
 * cible au-delà de la portée de poursuite (anti-fuite à l'autre bout du monde).
 */
public class GuardTargetingGoal extends Goal {
    private static final double CHASE_LIMIT = 24.0D;

    private final Villager villager;
    @Nullable
    private LivingEntity desired;

    public GuardTargetingGoal(Villager villager) {
        this.villager = villager;
        this.setFlags(EnumSet.of(Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        VillagerJobData data = JobAccess.get(villager);
        if (data == null || !data.isGuard()) {
            return false;
        }
        LivingEntity current = villager.getTarget();
        if (current != null && current.isAlive() && isValid(current)) {
            return false;
        }
        desired = findTarget(data.guardMode());
        return desired != null;
    }

    @Override
    public void start() {
        villager.setTarget(desired);
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity target = villager.getTarget();
        return target != null && target.isAlive() && isValid(target)
                && villager.distanceTo(target) <= CHASE_LIMIT;
    }

    @Override
    public void stop() {
        villager.setTarget(null);
        desired = null;
    }

    @Nullable
    private LivingEntity findTarget(GuardMode mode) {
        Player owner = ownerPlayer();

        // Agression directe sur le garde
        LivingEntity hurtBy = villager.getLastHurtByMob();
        if (hurtBy != null && hurtBy.isAlive() && isValid(hurtBy)) {
            double maxSelf = (mode == GuardMode.STAY_IMMOBILE) ? 4.0D : CHASE_LIMIT;
            if (villager.distanceTo(hurtBy) <= maxSelf) {
                return hurtBy;
            }
        }
        if (mode == GuardMode.STAY_IMMOBILE) {
            return null;
        }

        // Protection du propriétaire (riposte)
        if (owner != null && villager.distanceTo(owner) <= 32.0D) {
            LivingEntity ownerHurtBy = owner.getLastHurtByMob();
            if (ownerHurtBy != null && ownerHurtBy.isAlive() && isValid(ownerHurtBy)
                    && villager.distanceTo(ownerHurtBy) <= CHASE_LIMIT) {
                return ownerHurtBy;
            }
        }

        // Chasse aux monstres
        if (mode == GuardMode.ATTACK_HOSTILES) {
            List<Monster> monsters = villager.level().getEntitiesOfClass(Monster.class,
                    villager.getBoundingBox().inflate(JobTuning.GUARD_SCAN_RANGE),
                    m -> m.isAlive() && villager.hasLineOfSight(m));
            LivingEntity nearest = null;
            double best = Double.MAX_VALUE;
            for (Monster m : monsters) {
                double d = villager.distanceToSqr(m);
                if (d < best) {
                    best = d;
                    nearest = m;
                }
            }
            return nearest;
        }
        return null;
    }

    /** Cible valide = ni le propriétaire, ni un garde du même maître. */
    private boolean isValid(LivingEntity entity) {
        UUID ownerId = CaptiveStateManager.getOwner(villager).orElse(null);
        if (ownerId == null) {
            return true;
        }
        if (entity instanceof Player player) {
            if (player.getUUID().equals(ownerId) || player.isCreative() || player.isSpectator()) {
                return false;
            }
            return true;
        }
        if (entity instanceof Villager other) {
            // pas de tir ami entre gardes du même maître
            return !CaptiveStateManager.get(other).isOwnedBy(ownerId);
        }
        return true;
    }

    @Nullable
    private Player ownerPlayer() {
        UUID ownerId = CaptiveStateManager.getOwner(villager).orElse(null);
        return ownerId == null ? null : villager.level().getPlayerByUUID(ownerId);
    }
}
