package fr.night.slavemc.entity.goal;

import fr.night.slavemc.entity.ai.JobAccess;
import fr.night.slavemc.entity.data.WorkTaskType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/** CULTIVER : récolte les cultures mûres et replante (si la terre labourée est dessous). */
public class FarmGoal extends WorkTaskGoal {
    public FarmGoal(Villager villager) {
        super(villager);
    }

    @Override
    protected WorkTaskType taskType() {
        return WorkTaskType.FARM;
    }

    @Override
    protected boolean matches(BlockState state) {
        if (!(state.getBlock() instanceof CropBlock crop) || !crop.isMaxAge(state)) {
            return false;
        }
        var targets = JobAccess.getOrNone(villager).taskConfig().targetBlocks();
        return targets.isEmpty() || targets.contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    @Override
    protected void afterBreak(ServerLevel level, BlockPos broken, BlockState before) {
        if (!JobAccess.getOrNone(villager).taskConfig().replant()) {
            return;
        }
        if (before.getBlock() instanceof CropBlock crop
                && level.getBlockState(broken).isAir()
                && level.getBlockState(broken.below()).is(Blocks.FARMLAND)) {
            level.setBlockAndUpdate(broken, crop.getStateForAge(0));
        }
    }
}
