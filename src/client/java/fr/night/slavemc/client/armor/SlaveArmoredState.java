package fr.night.slavemc.client.armor;

import net.minecraft.world.item.ItemStack;

/**
 * Interface « duck » implémentée par VillagerRenderState (via mixin) pour
 * transporter l'armure équipée du villageois jusqu'au calque de rendu.
 */
public interface SlaveArmoredState {
    ItemStack slavemc$headArmor();

    ItemStack slavemc$chestArmor();

    ItemStack slavemc$legsArmor();

    ItemStack slavemc$feetArmor();

    void slavemc$setArmor(ItemStack head, ItemStack chest, ItemStack legs, ItemStack feet);
}
