package fr.night.slavemc.entity.ai;

import fr.night.slavemc.entity.data.WorkerInventory;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Cassage de bloc « à la main » par une entité : les mobs ne minent pas en
 * vanilla, on simule donc le cycle de minage côté serveur — progression selon la
 * dureté, fissures (destroyBlockProgress), puis récupération des drops dans
 * l'inventaire interne de l'ouvrier (pas d'items au sol). 1 énergie par bloc.
 */
public class MiningController {
    @Nullable
    private BlockPos target;
    private float progress = 0f;
    @Nullable
    private BlockPos lastBroken;

    public void setTarget(BlockPos pos) {
        if (target == null || !target.equals(pos)) {
            this.target = pos.immutable();
            this.progress = 0f;
        }
    }

    @Nullable
    public BlockPos target() {
        return target;
    }

    @Nullable
    public BlockPos lastBroken() {
        return lastBroken;
    }

    public void reset(Level level, int breakerId) {
        if (target != null) {
            level.destroyBlockProgress(breakerId, target, -1);
        }
        target = null;
        progress = 0f;
    }

    /** Avance le minage d'un tick. Retourne true le tick où le bloc casse. */
    public boolean tick(ServerLevel level, Villager villager, int toolTier) {
        if (target == null) {
            return false;
        }
        BlockState state = level.getBlockState(target);
        if (state.isAir()) {
            reset(level, villager.getId());
            return false;
        }
        float hardness = state.getDestroySpeed(level, target);
        if (hardness < 0) {
            reset(level, villager.getId());
            return false;
        }
        int destroyTicks = Math.max(1, Math.round(hardness * JobTuning.HARDNESS_TICK_FACTOR / Math.max(1, toolTier)));
        progress += 1.0f / destroyTicks;
        villager.swing(InteractionHand.MAIN_HAND);
        level.destroyBlockProgress(villager.getId(), target, Math.min(9, (int) (progress * 10)));

        if (progress >= 1.0f) {
            ItemStack tool = new ItemStack(Items.NETHERITE_PICKAXE);
            List<ItemStack> drops = Block.getDrops(state, level, target, level.getBlockEntity(target), villager, tool);
            level.destroyBlockProgress(villager.getId(), target, -1);
            level.destroyBlock(target, false); // particules + son, sans drops vanilla
            for (ItemStack drop : drops) {
                WorkerInventory inv = JobAccess.inv(villager).plus(drop,
                        leftover -> Block.popResource(level, villager.blockPosition(), leftover));
                JobAccess.setInv(villager, inv);
            }
            JobAccess.update(villager, d -> d.withEnergy(d.energy() - JobTuning.ENERGY_PER_BLOCK));
            lastBroken = target;
            target = null;
            progress = 0f;
            return true;
        }
        return false;
    }
}
