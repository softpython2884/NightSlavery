package fr.night.slavemc.entity.goal;

import fr.night.slavemc.entity.data.WorkTaskType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.state.BlockState;

/** COUPER : abat les bûches ; suit le tronc vers le haut tant qu'il reste des bûches à portée. */
public class ChopTreeGoal extends WorkTaskGoal {
    public ChopTreeGoal(Villager villager) {
        super(villager);
    }

    @Override
    protected WorkTaskType taskType() {
        return WorkTaskType.CHOP;
    }

    @Override
    protected boolean matches(BlockState state) {
        return state.is(BlockTags.LOGS);
    }

    @Override
    protected void afterBreak(ServerLevel level, BlockPos broken, BlockState before) {
        // Suit le tronc : si la bûche du dessus existe, on l'enchaîne (tant qu'à portée).
        BlockPos above = broken.above();
        if (level.getBlockState(above).is(BlockTags.LOGS)) {
            mining.setTarget(above);
        }
    }
}
