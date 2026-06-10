package fr.night.slavemc.entity.data;

import com.mojang.serialization.Codec;
import fr.night.slavemc.entity.ai.JobTuning;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Inventaire interne d'un ouvrier (persisté via attachment dédié plutôt que via
 * les hooks de sauvegarde d'entité, qui passent par ValueInput/ValueOutput en
 * 1.21.11). Immuable : les ajouts/retraits renvoient une nouvelle instance.
 */
public record WorkerInventory(List<ItemStack> items) {
    public static final WorkerInventory EMPTY = new WorkerInventory(List.of());

    public static final Codec<WorkerInventory> CODEC =
            ItemStack.OPTIONAL_CODEC.listOf().xmap(WorkerInventory::new, WorkerInventory::items);

    public boolean isEmpty() {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    public int occupied() {
        return (int) items.stream().filter(s -> !s.isEmpty()).count();
    }

    public boolean isFull() {
        return occupied() >= JobTuning.WORKER_INV_SIZE;
    }

    /** Ajoute un drop ; le surplus éventuel est passé à {@code overflow} (à droper au sol). */
    public WorkerInventory plus(ItemStack drop, Consumer<ItemStack> overflow) {
        List<ItemStack> copy = new ArrayList<>();
        for (ItemStack s : items) {
            copy.add(s.copy());
        }
        ItemStack remaining = drop.copy();
        for (ItemStack s : copy) {
            if (remaining.isEmpty()) {
                break;
            }
            if (ItemStack.isSameItemSameComponents(s, remaining)) {
                int room = s.getMaxStackSize() - s.getCount();
                if (room > 0) {
                    int n = Math.min(room, remaining.getCount());
                    s.grow(n);
                    remaining.shrink(n);
                }
            }
        }
        while (!remaining.isEmpty() && copy.size() < JobTuning.WORKER_INV_SIZE) {
            int n = Math.min(remaining.getMaxStackSize(), remaining.getCount());
            copy.add(remaining.split(n));
        }
        if (!remaining.isEmpty() && overflow != null) {
            overflow.accept(remaining);
        }
        return new WorkerInventory(List.copyOf(copy));
    }
}
