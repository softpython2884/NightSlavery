package fr.night.slavemc.entity.goal;

import fr.night.slavemc.entity.ai.JobAccess;
import fr.night.slavemc.entity.ai.MineTargets;
import fr.night.slavemc.entity.data.TaskConfig;
import fr.night.slavemc.entity.data.WorkTaskType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.state.BlockState;

/** MINER : casse les minerais (preset par défaut) ou les blocs configurés, dans la zone. */
public class MineGoal extends WorkTaskGoal {
    public MineGoal(Villager villager) {
        super(villager);
    }

    @Override
    protected WorkTaskType taskType() {
        return WorkTaskType.MINE;
    }

    @Override
    protected boolean matches(BlockState state) {
        TaskConfig config = JobAccess.getOrNone(villager).taskConfig();
        if (config.targetBlocks().isEmpty()) {
            return MineTargets.isOre(state.getBlock());
        }
        Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return config.targetBlocks().contains(id);
    }
}
