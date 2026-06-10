package fr.night.slavemc.restraint;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;

/**
 * Détection d'arme en 1.21.11 : les épées/haches/masses portent le data
 * component WEAPON (les classes SwordItem & co ont été aplaties) ; les armes
 * à distance restent des classes (BowItem/CrossbowItem) ou des components
 * dédiés (PIERCING_WEAPON trident, KINETIC_WEAPON).
 */
public final class Weapons {
    private Weapons() {
    }

    public static boolean isWeapon(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.has(DataComponents.WEAPON)
                || stack.has(DataComponents.PIERCING_WEAPON)
                || stack.has(DataComponents.KINETIC_WEAPON)
                || stack.getItem() instanceof BowItem
                || stack.getItem() instanceof CrossbowItem;
    }
}
