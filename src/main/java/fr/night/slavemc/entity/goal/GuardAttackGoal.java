package fr.night.slavemc.entity.goal;

import fr.night.slavemc.entity.ai.JobAccess;
import fr.night.slavemc.entity.ai.JobTuning;
import fr.night.slavemc.entity.data.GuardMode;
import fr.night.slavemc.entity.data.VillagerJobData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.EnumSet;

/**
 * Combat du garde — melee OU à distance selon l'arme en main (arc/arbalète).
 * Le tir est autonome (spawn direct d'une flèche, pas de dépendance à
 * RangedAttackMob). Flèches illimitées (façon squelette).
 * STAY_IMMOBILE : ne se déplace pas (frappe au contact / tire à vue).
 */
public class GuardAttackGoal extends Goal {
    private static final int MELEE_COOLDOWN = 20;
    private static final int RANGED_COOLDOWN = 35;
    private static final double RANGED_MAX = 16.0D;
    private static final double RANGED_KEEP = 6.0D;

    private final Villager villager;
    private int cooldown = 0;

    public GuardAttackGoal(Villager villager) {
        this.villager = villager;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        VillagerJobData data = JobAccess.get(villager);
        if (data == null || !data.isGuard()) {
            return false;
        }
        LivingEntity target = villager.getTarget();
        return target != null && target.isAlive();
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = villager.getTarget();
        if (target == null) {
            return;
        }
        villager.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (cooldown > 0) {
            cooldown--;
        }
        boolean immobile = JobAccess.getOrNone(villager).guardMode() == GuardMode.STAY_IMMOBILE;
        ItemStack weapon = villager.getMainHandItem();
        boolean ranged = weapon.getItem() instanceof BowItem || weapon.getItem() instanceof CrossbowItem;

        if (ranged) {
            tickRanged(target, weapon, immobile);
        } else {
            tickMelee(target, immobile);
        }
    }

    private void tickMelee(LivingEntity target, boolean immobile) {
        boolean inRange = villager.isWithinMeleeAttackRange(target);
        if (!immobile && !inRange) {
            villager.getNavigation().moveTo(target, JobTuning.GUARD_SPEED);
        } else {
            villager.getNavigation().stop();
        }
        if (inRange && cooldown <= 0) {
            cooldown = MELEE_COOLDOWN;
            villager.swing(InteractionHand.MAIN_HAND);
            if (villager.level() instanceof ServerLevel serverLevel) {
                villager.doHurtTarget(serverLevel, target);
            }
        }
    }

    private void tickRanged(LivingEntity target, ItemStack weapon, boolean immobile) {
        double dist = villager.distanceTo(target);
        if (!immobile) {
            if (dist > RANGED_MAX - 1) {
                villager.getNavigation().moveTo(target, JobTuning.GUARD_SPEED);
            } else {
                villager.getNavigation().stop();
            }
        } else {
            villager.getNavigation().stop();
        }
        if (dist <= RANGED_MAX && cooldown <= 0 && villager.hasLineOfSight(target)
                && villager.level() instanceof ServerLevel serverLevel) {
            cooldown = RANGED_COOLDOWN;
            shootArrow(serverLevel, target, weapon);
        }
    }

    private void shootArrow(ServerLevel level, LivingEntity target, ItemStack weapon) {
        Arrow arrow = new Arrow(level, villager, new ItemStack(Items.ARROW), weapon);
        double dx = target.getX() - villager.getX();
        double dy = target.getY(0.3333D) - arrow.getY();
        double dz = target.getZ() - villager.getZ();
        double horiz = Math.sqrt(dx * dx + dz * dz);
        arrow.shoot(dx, dy + horiz * 0.2D, dz, 1.6F, 6.0F);
        villager.swing(InteractionHand.MAIN_HAND);
        level.playSound(null, villager.getX(), villager.getY(), villager.getZ(),
                SoundEvents.SKELETON_SHOOT, SoundSource.HOSTILE, 1.0F, 1.0F / (villager.getRandom().nextFloat() * 0.4F + 0.8F));
        level.addFreshEntity(arrow);
    }

    @Override
    public void stop() {
        villager.getNavigation().stop();
        cooldown = 0;
    }
}
