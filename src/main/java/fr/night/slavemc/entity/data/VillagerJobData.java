package fr.night.slavemc.entity.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.night.slavemc.entity.ai.JobTuning;
import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.Optional;

/**
 * État « métier » persistant d'un villageois captif (par-dessus le CaptiveData
 * partagé qui porte état/propriétaire/ancre). Stocké via attachment dédié,
 * SANS initialiseur (un villageois libre n'a jamais cet attachment).
 * L'état IA transitoire (progression de minage, curseurs de scan) vit sur les
 * Goals, pas ici.
 */
public record VillagerJobData(
        JobRole role,
        WorkTaskType taskType,
        TaskConfig taskConfig,
        int energy,
        WorkerStatus status,
        List<BlockPos> depositChests,
        List<BlockPos> supplyChests,
        GuardMode guardMode,
        List<BlockPos> waypoints,
        boolean patrolLoop,
        PrisonMode prisonMode,
        int prisonerProgress,
        int posterTier,
        Optional<BlockPos> prisonOutputPos
) {
    public static final VillagerJobData NONE = new VillagerJobData(
            JobRole.NONE, WorkTaskType.NONE, TaskConfig.DEFAULT,
            JobTuning.ENERGY_MAX, WorkerStatus.IDLE,
            List.of(), List.of(),
            GuardMode.RETALIATE, List.of(), true,
            PrisonMode.POSTERS, 0, 1, Optional.empty());

    public static final Codec<VillagerJobData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            JobRole.CODEC.optionalFieldOf("role", JobRole.NONE).forGetter(VillagerJobData::role),
            WorkTaskType.CODEC.optionalFieldOf("task", WorkTaskType.NONE).forGetter(VillagerJobData::taskType),
            TaskConfig.CODEC.optionalFieldOf("task_config", TaskConfig.DEFAULT).forGetter(VillagerJobData::taskConfig),
            Codec.INT.optionalFieldOf("energy", JobTuning.ENERGY_MAX).forGetter(VillagerJobData::energy),
            WorkerStatus.CODEC.optionalFieldOf("status", WorkerStatus.IDLE).forGetter(VillagerJobData::status),
            BlockPos.CODEC.listOf().optionalFieldOf("deposit_chests", List.of()).forGetter(VillagerJobData::depositChests),
            BlockPos.CODEC.listOf().optionalFieldOf("supply_chests", List.of()).forGetter(VillagerJobData::supplyChests),
            GuardMode.CODEC.optionalFieldOf("guard_mode", GuardMode.RETALIATE).forGetter(VillagerJobData::guardMode),
            BlockPos.CODEC.listOf().optionalFieldOf("waypoints", List.of()).forGetter(VillagerJobData::waypoints),
            Codec.BOOL.optionalFieldOf("patrol_loop", true).forGetter(VillagerJobData::patrolLoop),
            PrisonMode.CODEC.optionalFieldOf("prison_mode", PrisonMode.POSTERS).forGetter(VillagerJobData::prisonMode),
            Codec.INT.optionalFieldOf("prisoner_progress", 0).forGetter(VillagerJobData::prisonerProgress),
            Codec.INT.optionalFieldOf("poster_tier", 1).forGetter(VillagerJobData::posterTier),
            BlockPos.CODEC.optionalFieldOf("prison_output").forGetter(VillagerJobData::prisonOutputPos)
    ).apply(instance, VillagerJobData::new));

    public boolean isManaged() {
        return role != JobRole.NONE;
    }

    public boolean isWorker() {
        return role == JobRole.WORKER;
    }

    public boolean isGuard() {
        return role == JobRole.GUARD;
    }

    public boolean isPrisoner() {
        return role == JobRole.PRISONER;
    }

    // --- with* ---
    public VillagerJobData withRole(JobRole v) {
        return new VillagerJobData(v, taskType, taskConfig, energy, status, depositChests, supplyChests, guardMode, waypoints, patrolLoop, prisonMode, prisonerProgress, posterTier, prisonOutputPos);
    }

    public VillagerJobData withTaskType(WorkTaskType v) {
        return new VillagerJobData(role, v, taskConfig, energy, status, depositChests, supplyChests, guardMode, waypoints, patrolLoop, prisonMode, prisonerProgress, posterTier, prisonOutputPos);
    }

    public VillagerJobData withTaskConfig(TaskConfig v) {
        return new VillagerJobData(role, taskType, v, energy, status, depositChests, supplyChests, guardMode, waypoints, patrolLoop, prisonMode, prisonerProgress, posterTier, prisonOutputPos);
    }

    public VillagerJobData withEnergy(int v) {
        return new VillagerJobData(role, taskType, taskConfig, Math.max(0, Math.min(JobTuning.ENERGY_MAX, v)), status, depositChests, supplyChests, guardMode, waypoints, patrolLoop, prisonMode, prisonerProgress, posterTier, prisonOutputPos);
    }

    public VillagerJobData withStatus(WorkerStatus v) {
        return new VillagerJobData(role, taskType, taskConfig, energy, v, depositChests, supplyChests, guardMode, waypoints, patrolLoop, prisonMode, prisonerProgress, posterTier, prisonOutputPos);
    }

    public VillagerJobData withDepositChests(List<BlockPos> v) {
        return new VillagerJobData(role, taskType, taskConfig, energy, status, List.copyOf(v), supplyChests, guardMode, waypoints, patrolLoop, prisonMode, prisonerProgress, posterTier, prisonOutputPos);
    }

    public VillagerJobData withSupplyChests(List<BlockPos> v) {
        return new VillagerJobData(role, taskType, taskConfig, energy, status, depositChests, List.copyOf(v), guardMode, waypoints, patrolLoop, prisonMode, prisonerProgress, posterTier, prisonOutputPos);
    }

    public VillagerJobData withGuardMode(GuardMode v) {
        return new VillagerJobData(role, taskType, taskConfig, energy, status, depositChests, supplyChests, v, waypoints, patrolLoop, prisonMode, prisonerProgress, posterTier, prisonOutputPos);
    }

    public VillagerJobData withWaypoints(List<BlockPos> v) {
        return new VillagerJobData(role, taskType, taskConfig, energy, status, depositChests, supplyChests, guardMode, List.copyOf(v), patrolLoop, prisonMode, prisonerProgress, posterTier, prisonOutputPos);
    }

    public VillagerJobData withPatrolLoop(boolean v) {
        return new VillagerJobData(role, taskType, taskConfig, energy, status, depositChests, supplyChests, guardMode, waypoints, v, prisonMode, prisonerProgress, posterTier, prisonOutputPos);
    }

    public VillagerJobData withPrisonMode(PrisonMode v) {
        return new VillagerJobData(role, taskType, taskConfig, energy, status, depositChests, supplyChests, guardMode, waypoints, patrolLoop, v, prisonerProgress, posterTier, prisonOutputPos);
    }

    public VillagerJobData withPrisonerProgress(int v) {
        return new VillagerJobData(role, taskType, taskConfig, energy, status, depositChests, supplyChests, guardMode, waypoints, patrolLoop, prisonMode, v, posterTier, prisonOutputPos);
    }

    public VillagerJobData withPosterTier(int v) {
        return new VillagerJobData(role, taskType, taskConfig, energy, status, depositChests, supplyChests, guardMode, waypoints, patrolLoop, prisonMode, prisonerProgress, v, prisonOutputPos);
    }

    public VillagerJobData withPrisonOutputPos(Optional<BlockPos> v) {
        return new VillagerJobData(role, taskType, taskConfig, energy, status, depositChests, supplyChests, guardMode, waypoints, patrolLoop, prisonMode, prisonerProgress, posterTier, v);
    }
}
