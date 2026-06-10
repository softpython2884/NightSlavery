package fr.night.slavemc.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Optional;

/** Insertion/extraction simples dans un conteneur (coffre, tonneau…) à une position. */
public final class ContainerHelper {
    private ContainerHelper() {
    }

    /** Conteneur le plus proche d'un centre, dans un rayon. */
    public static Optional<BlockPos> nearestContainer(Level level, BlockPos center, int range) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-range, -range, -range),
                center.offset(range, range, range))) {
            if (isContainer(level, pos)) {
                double d = center.distSqr(pos);
                if (d < bestDist) {
                    bestDist = d;
                    best = pos.immutable();
                }
            }
        }
        return Optional.ofNullable(best);
    }

    /** Retire UN item de nourriture du conteneur (ou EMPTY). */
    public static ItemStack extractOneFood(Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof Container container)) {
            return ItemStack.EMPTY;
        }
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack s = container.getItem(i);
            if (!s.isEmpty() && s.has(DataComponents.FOOD)) {
                ItemStack one = container.removeItem(i, 1);
                container.setChanged();
                return one;
            }
        }
        return ItemStack.EMPTY;
    }

    public static boolean hasFood(Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof Container container)) {
            return false;
        }
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack s = container.getItem(i);
            if (!s.isEmpty() && s.has(DataComponents.FOOD)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isContainer(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof Container;
    }

    /** Insère le stack (mute en place). true si TOUT a été inséré. */
    public static boolean insert(Level level, BlockPos pos, ItemStack stack) {
        if (!(level.getBlockEntity(pos) instanceof Container container)) {
            return false;
        }
        for (int i = 0; i < container.getContainerSize() && !stack.isEmpty(); i++) {
            if (!container.canPlaceItem(i, stack)) {
                continue;
            }
            ItemStack slot = container.getItem(i);
            int max = stack.getMaxStackSize();
            if (slot.isEmpty()) {
                int n = Math.min(stack.getCount(), max);
                container.setItem(i, stack.split(n));
            } else if (ItemStack.isSameItemSameComponents(slot, stack)) {
                int room = max - slot.getCount();
                if (room > 0) {
                    int n = Math.min(room, stack.getCount());
                    slot.grow(n);
                    stack.shrink(n);
                }
            }
        }
        boolean fully = stack.isEmpty();
        container.setChanged();
        return fully;
    }

    /** Y a-t-il de la place pour au moins un item de ce type ? */
    public static boolean hasSpace(Level level, BlockPos pos, ItemStack sample) {
        if (!(level.getBlockEntity(pos) instanceof Container container)) {
            return false;
        }
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack slot = container.getItem(i);
            if (slot.isEmpty()) {
                return true;
            }
            if (ItemStack.isSameItemSameComponents(slot, sample) && slot.getCount() < sample.getMaxStackSize()) {
                return true;
            }
        }
        return false;
    }
}
