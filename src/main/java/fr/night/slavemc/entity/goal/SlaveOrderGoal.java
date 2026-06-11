package fr.night.slavemc.entity.goal;

import fr.night.slavemc.entity.ai.JobAccess;
import fr.night.slavemc.entity.ai.JobTuning;
import fr.night.slavemc.registry.ModAttachments;
import fr.night.slavemc.state.CaptiveStateManager;
import fr.night.slavemc.state.SlaveOrder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.npc.villager.Villager;

import java.util.EnumSet;

/**
 * Ordres donnés à un OUVRIER villageois depuis le sceptre :
 *  - HEEL : il suit le propriétaire (« au pied ») ;
 *  - STAY : il revient/reste au point posé.
 * Priorité AU-DESSUS des tâches : un ordre actif prime sur le travail.
 * FREE_ROAM = inactif → l'ouvrier vaque à ses tâches normalement.
 */
public class SlaveOrderGoal extends Goal {
    private static final double HEEL_FOLLOW = 4.0D;     // se rapproche jusqu'à 4 blocs du maître
    private static final double STAY_TOLERANCE = 3.0D;  // tolérance autour du point « reste ici »

    private final Villager villager;

    public SlaveOrderGoal(Villager villager) {
        this.villager = villager;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    private SlaveOrder order() {
        if (!JobAccess.getOrNone(villager).isWorker()) {
            return SlaveOrder.FREE;
        }
        return villager.getAttachedOrCreate(ModAttachments.SLAVE_ORDER);
    }

    private ServerPlayer owner() {
        if (!(villager.level() instanceof ServerLevel level) || level.getServer() == null) {
            return null;
        }
        return CaptiveStateManager.get(villager).owner()
                .map(level.getServer().getPlayerList()::getPlayer).orElse(null);
    }

    @Override
    public boolean canUse() {
        SlaveOrder o = order();
        if (o.type() == SlaveOrder.Type.HEEL) {
            ServerPlayer owner = owner();
            return owner != null && owner.level() == villager.level()
                    && villager.distanceTo(owner) > HEEL_FOLLOW;
        }
        if (o.type() == SlaveOrder.Type.STAY) {
            BlockPos p = o.stayPos().orElse(null);
            return p != null && villager.distanceToSqr(p.getX() + 0.5, p.getY(), p.getZ() + 0.5)
                    > STAY_TOLERANCE * STAY_TOLERANCE;
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void start() {
        moveToTarget();
    }

    @Override
    public void tick() {
        if (villager.getNavigation().isDone()) {
            moveToTarget(); // le maître bouge → on relance la nav
        }
        if (order().type() == SlaveOrder.Type.HEEL) {
            ServerPlayer owner = owner();
            if (owner != null) {
                villager.getLookControl().setLookAt(owner);
            }
        }
    }

    private void moveToTarget() {
        SlaveOrder o = order();
        if (o.type() == SlaveOrder.Type.HEEL) {
            ServerPlayer owner = owner();
            if (owner != null) {
                villager.getNavigation().moveTo(owner, JobTuning.WORK_SPEED);
            }
        } else if (o.type() == SlaveOrder.Type.STAY) {
            o.stayPos().ifPresent(p -> villager.getNavigation().moveTo(
                    p.getX() + 0.5, p.getY(), p.getZ() + 0.5, JobTuning.WORK_SPEED));
        }
    }

    @Override
    public void stop() {
        villager.getNavigation().stop();
    }
}
