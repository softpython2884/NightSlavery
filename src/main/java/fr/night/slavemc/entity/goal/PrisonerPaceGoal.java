package fr.night.slavemc.entity.goal;

import fr.night.slavemc.entity.ai.JobAccess;
import fr.night.slavemc.entity.ai.JobTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.npc.villager.Villager;

import java.util.EnumSet;

/**
 * Le prisonnier tourne en rond dans sa cellule : déplacements lents et confinés
 * autour de l'endroit où il a été emprisonné (son « foyer »).
 */
public class PrisonerPaceGoal extends Goal {
    private final Villager villager;
    private BlockPos home;
    private int timer = 0;

    public PrisonerPaceGoal(Villager villager) {
        this.villager = villager;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return JobAccess.getOrNone(villager).isPrisoner();
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void start() {
        if (home == null) {
            home = villager.blockPosition();
        }
    }

    @Override
    public void tick() {
        if (home == null) {
            home = villager.blockPosition();
        }
        double dist = Math.sqrt(villager.distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5));
        if (dist > JobTuning.PRISON_RADIUS + 2.0D) {
            villager.getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.5D);
            return;
        }
        if (villager.getNavigation().isDone()) {
            timer++;
            if (timer >= JobTuning.PACE_INTERVAL_TICKS) {
                timer = 0;
                int r = (int) JobTuning.PRISON_RADIUS;
                double tx = home.getX() + 0.5 + villager.getRandom().nextInt(r * 2 + 1) - r;
                double tz = home.getZ() + 0.5 + villager.getRandom().nextInt(r * 2 + 1) - r;
                villager.getNavigation().moveTo(tx, home.getY(), tz, 0.4D);
            }
        }
    }

    @Override
    public void stop() {
        villager.getNavigation().stop();
        timer = 0;
    }
}
