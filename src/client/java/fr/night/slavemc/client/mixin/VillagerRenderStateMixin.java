package fr.night.slavemc.client.mixin;

import fr.night.slavemc.client.armor.SlaveArmoredState;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Ajoute 4 emplacements d'armure au render-state du villageois (pour le calque). */
@Mixin(VillagerRenderState.class)
public class VillagerRenderStateMixin implements SlaveArmoredState {
    @Unique
    private ItemStack slavemc$head = ItemStack.EMPTY;
    @Unique
    private ItemStack slavemc$chest = ItemStack.EMPTY;
    @Unique
    private ItemStack slavemc$legs = ItemStack.EMPTY;
    @Unique
    private ItemStack slavemc$feet = ItemStack.EMPTY;

    @Override
    public ItemStack slavemc$headArmor() {
        return slavemc$head;
    }

    @Override
    public ItemStack slavemc$chestArmor() {
        return slavemc$chest;
    }

    @Override
    public ItemStack slavemc$legsArmor() {
        return slavemc$legs;
    }

    @Override
    public ItemStack slavemc$feetArmor() {
        return slavemc$feet;
    }

    @Override
    public void slavemc$setArmor(ItemStack head, ItemStack chest, ItemStack legs, ItemStack feet) {
        this.slavemc$head = head;
        this.slavemc$chest = chest;
        this.slavemc$legs = legs;
        this.slavemc$feet = feet;
    }
}
