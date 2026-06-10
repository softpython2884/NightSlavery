package fr.night.slavemc.entity.goal;

import fr.night.slavemc.entity.ai.JobAccess;
import fr.night.slavemc.entity.ai.JobTuning;
import fr.night.slavemc.entity.data.GuardMode;
import fr.night.slavemc.entity.data.VillagerJobData;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.npc.villager.Villager;

import java.util.EnumSet;
import java.util.List;

/**
 * Ronde du garde entre ses waypoints (ou maintien d'un poste si 1 seul point).
 * Inactif si STAY_IMMOBILE, si aucune cible n'est en cours (le combat préempte),
 * ou sans waypoint. Boucle ou aller-retour selon patrolLoop.
 */
public class GuardPatrolGoal extends Goal {
    private final Villager villager;
    private int index = 0;
    private int holdTimer = 0;
    private int direction = 1; // pour le ping-pong

    public GuardPatrolGoal(Villager villager) {
        this.villager = villager;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        VillagerJobData data = JobAccess.get(villager);
        if (data == null || !data.isGuard() || data.guardMode() == GuardMode.STAY_IMMOBILE) {
            return false;
        }
        if (villager.getTarget() != null && villager.getTarget().isAlive()) {
            return false; // le combat (GuardDefendGoal) a la priorité
        }
        return !data.waypoints().isEmpty();
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void start() {
        List<BlockPos> wps = JobAccess.getOrNone(villager).waypoints();
        index = nearestIndex(wps);
        holdTimer = 0;
        moveToCurrent(wps);
    }

    @Override
    public void tick() {
        List<BlockPos> wps = JobAccess.getOrNone(villager).waypoints();
        if (wps.isEmpty()) {
            return;
        }
        if (index >= wps.size()) {
            index = wps.size() - 1;
        }
        BlockPos target = wps.get(index);
        villager.getLookControl().setLookAt(target.getX() + 0.5, target.getY() + 1, target.getZ() + 0.5);

        if (villager.getNavigation().isDone()) {
            holdTimer++;
            if (holdTimer >= JobTuning.WAYPOINT_HOLD_TICKS) {
                holdTimer = 0;
                advance(wps.size());
                moveToCurrent(wps);
            }
        }
    }

    @Override
    public void stop() {
        villager.getNavigation().stop();
        holdTimer = 0;
    }

    private void advance(int size) {
        if (size <= 1) {
            return;
        }
        boolean loop = JobAccess.getOrNone(villager).patrolLoop();
        if (loop) {
            index = (index + 1) % size;
        } else {
            if (index + direction < 0 || index + direction >= size) {
                direction = -direction;
            }
            index += direction;
        }
    }

    private void moveToCurrent(List<BlockPos> wps) {
        if (wps.isEmpty()) {
            return;
        }
        BlockPos p = wps.get(Math.min(index, wps.size() - 1));
        villager.getNavigation().moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, JobTuning.GUARD_SPEED);
    }

    private int nearestIndex(List<BlockPos> wps) {
        int best = 0;
        double bestDist = Double.MAX_VALUE;
        for (int i = 0; i < wps.size(); i++) {
            double d = villager.distanceToSqr(wps.get(i).getX() + 0.5, wps.get(i).getY(), wps.get(i).getZ() + 0.5);
            if (d < bestDist) {
                bestDist = d;
                best = i;
            }
        }
        return best;
    }
}
