package fr.night.slavemc.entity.goal;

import fr.night.slavemc.entity.ai.JobAccess;
import fr.night.slavemc.entity.ai.JobTuning;
import fr.night.slavemc.entity.ai.MiningController;
import fr.night.slavemc.entity.ai.WorkNav;
import fr.night.slavemc.entity.ai.WorkScanner;
import fr.night.slavemc.entity.data.VillagerJobData;
import fr.night.slavemc.entity.data.WorkTaskType;
import fr.night.slavemc.entity.data.WorkerStatus;
import fr.night.slavemc.state.Anchor;
import fr.night.slavemc.state.CaptiveStateManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * Base commune des tâches d'ouvrier (CULTIVER / COUPER / MINER) : trouve une
 * cible dans la zone, s'en approche, la casse via le MiningController, gère le
 * blocage (stuck) et le re-scan. Les sous-classes définissent quels blocs cibler
 * et quoi faire après cassage (replanter, suivre le tronc…).
 */
public abstract class WorkTaskGoal extends Goal {
    protected final Villager villager;
    protected final MiningController mining = new MiningController();
    private int rescanTimer = 0;
    private int stuckTicks = 0;

    protected WorkTaskGoal(Villager villager) {
        this.villager = villager;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    protected abstract WorkTaskType taskType();

    protected abstract boolean matches(BlockState state);

    /** Hook après cassage (replant, suivi de tronc…). Par défaut : rien. */
    protected void afterBreak(ServerLevel level, BlockPos broken, BlockState before) {
    }

    @Nullable
    private Anchor anchor() {
        return CaptiveStateManager.get(villager).anchor().orElse(null);
    }

    private boolean baseReady() {
        VillagerJobData data = JobAccess.get(villager);
        return data != null && data.isWorker() && data.taskType() == taskType()
                && data.energy() > 0 && !JobAccess.inv(villager).isFull();
    }

    @Override
    public boolean canUse() {
        if (!baseReady() || !(villager.level() instanceof ServerLevel level)) {
            return false;
        }
        Anchor anchor = anchor();
        if (anchor == null) {
            return false;
        }
        BlockPos target = WorkScanner.findNearest(level, villager, anchor, this::matches);
        if (target == null) {
            return false;
        }
        mining.setTarget(target);
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return baseReady();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        JobAccess.update(villager, d -> d.withStatus(WorkerStatus.WORKING));
        stuckTicks = 0;
        if (mining.target() != null) {
            WorkNav.moveTo(villager, mining.target(), JobTuning.WORK_SPEED);
        }
    }

    @Override
    public void tick() {
        if (!(villager.level() instanceof ServerLevel level)) {
            return;
        }
        if (mining.target() == null) {
            if (--rescanTimer <= 0) {
                rescanTimer = JobTuning.SCAN_COOLDOWN_TICKS;
                Anchor anchor = anchor();
                if (anchor != null) {
                    BlockPos t = WorkScanner.findNearest(level, villager, anchor, this::matches);
                    if (t != null) {
                        mining.setTarget(t);
                        WorkNav.moveTo(villager, t, JobTuning.WORK_SPEED);
                    }
                }
            }
            return;
        }
        BlockPos target = mining.target();
        villager.getLookControl().setLookAt(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5);

        if (!WorkNav.inReach(villager, target)) {
            if (villager.getNavigation().isDone()) {
                if (++stuckTicks > JobTuning.STUCK_TICKS) {
                    // cible injoignable : on l'abandonne
                    mining.reset(level, villager.getId());
                    stuckTicks = 0;
                } else {
                    WorkNav.moveTo(villager, target, JobTuning.WORK_SPEED);
                }
            }
            return;
        }
        stuckTicks = 0;
        villager.getNavigation().stop();
        BlockState before = level.getBlockState(target);
        int toolTier = JobAccess.getOrNone(villager).taskConfig().toolTier();
        if (mining.tick(level, villager, toolTier)) {
            afterBreak(level, target, before);
        }
    }

    @Override
    public void stop() {
        if (villager.level() instanceof ServerLevel level) {
            mining.reset(level, villager.getId());
        }
        villager.getNavigation().stop();
        stuckTicks = 0;
        if (JobAccess.getOrNone(villager).status() == WorkerStatus.WORKING) {
            JobAccess.update(villager, d -> d.withStatus(WorkerStatus.IDLE));
        }
    }
}
