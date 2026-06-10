package fr.night.slavemc.entity.goal;

import fr.night.slavemc.entity.ai.JobAccess;
import fr.night.slavemc.entity.ai.JobTuning;
import fr.night.slavemc.state.Anchor;
import fr.night.slavemc.state.CaptiveStateManager;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.npc.villager.Villager;

import java.util.EnumSet;
import java.util.Optional;

/**
 * Laisse douce : si l'ouvrier sort de sa zone de travail (ancre magnétite), il
 * y revient. Priorité basse — n'interrompt pas le travail/dépôt/repas.
 */
public class ReturnToAnchorGoal extends Goal {
    private final Villager villager;

    public ReturnToAnchorGoal(Villager villager) {
        this.villager = villager;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    private Optional<Anchor> anchor() {
        if (!JobAccess.getOrNone(villager).isWorker()) {
            return Optional.empty();
        }
        return CaptiveStateManager.get(villager).anchor();
    }

    @Override
    public boolean canUse() {
        Optional<Anchor> a = anchor();
        return a.isPresent() && !a.get().contains(villager);
    }

    @Override
    public boolean canContinueToUse() {
        Optional<Anchor> a = anchor();
        if (a.isEmpty()) {
            return false;
        }
        // continue tant qu'on n'est pas revenu près du centre
        return villager.distanceToSqr(a.get().center().getX() + 0.5, a.get().center().getY(),
                a.get().center().getZ() + 0.5) > 9.0D;
    }

    @Override
    public void start() {
        anchor().ifPresent(a -> villager.getNavigation().moveTo(
                a.center().getX() + 0.5, a.center().getY(), a.center().getZ() + 0.5, JobTuning.WORK_SPEED));
    }

    @Override
    public void stop() {
        villager.getNavigation().stop();
    }
}
