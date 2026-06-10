package fr.night.slavemc.restraint;

import fr.night.slavemc.registry.ModComponents;
import fr.night.slavemc.registry.ModItems;
import fr.night.slavemc.state.ArmorBackup;
import fr.night.slavemc.state.CaptiveStateManager;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.Optional;

/**
 * Construction et pose de l'équipement forcé de l'esclave :
 * plastron + jambières en CUIVRE VANILLA (pas de casque) + FERS AUX PIEDS custom,
 * le tout : Malédiction du lien éternel + Incassable + marqueur SLAVE_LOCKED.
 * L'armure d'origine est rendue au joueur (inventaire, débordement au sol)
 * et sauvegardée dans CaptiveData.armorBackup pour audit.
 */
public final class ForcedEquipment {
    private ForcedEquipment() {
    }

    public static boolean isLocked(ItemStack stack) {
        return !stack.isEmpty() && stack.has(ModComponents.SLAVE_LOCKED);
    }

    private static ItemStack lock(ItemStack stack, ServerPlayer context) {
        Holder<Enchantment> bindingCurse = context.level().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.BINDING_CURSE);
        stack.enchant(bindingCurse, 1);
        stack.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        stack.set(ModComponents.SLAVE_LOCKED, Unit.INSTANCE);
        return stack;
    }

    public static ItemStack lockedChestplate(ServerPlayer context) {
        return lock(new ItemStack(Items.COPPER_CHESTPLATE), context);
    }

    public static ItemStack lockedLeggings(ServerPlayer context) {
        return lock(new ItemStack(Items.COPPER_LEGGINGS), context);
    }

    public static ItemStack lockedShackles(ServerPlayer context) {
        ItemStack shackles = lock(new ItemStack(ModItems.FOOT_SHACKLES), context);
        shackles.set(ModComponents.ESCAPE_DAMAGE, 0);
        return shackles;
    }

    public static ItemStack lockedChainmailChest(ServerPlayer context) {
        return lock(new ItemStack(Items.CHAINMAIL_CHESTPLATE), context);
    }

    public static ItemStack lockedChainmailLegs(ServerPlayer context) {
        return lock(new ItemStack(Items.CHAINMAIL_LEGGINGS), context);
    }

    /** Tenue de prisonnier : cotte de mailles (plastron + jambières), sans casque ni bottes. */
    public static void applyPrisonerOutfit(ServerPlayer captive) {
        ItemStack head = captive.getItemBySlot(EquipmentSlot.HEAD).copy();
        ItemStack chest = captive.getItemBySlot(EquipmentSlot.CHEST).copy();
        ItemStack legs = captive.getItemBySlot(EquipmentSlot.LEGS).copy();
        ItemStack feet = captive.getItemBySlot(EquipmentSlot.FEET).copy();
        CaptiveStateManager.update(captive, data ->
                data.withArmorBackup(Optional.of(new ArmorBackup(head, chest, legs, feet))));
        giveBack(captive, captive.getItemBySlot(EquipmentSlot.HEAD));
        giveBack(captive, captive.getItemBySlot(EquipmentSlot.CHEST));
        giveBack(captive, captive.getItemBySlot(EquipmentSlot.LEGS));
        giveBack(captive, captive.getItemBySlot(EquipmentSlot.FEET));
        captive.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        captive.setItemSlot(EquipmentSlot.CHEST, lockedChainmailChest(captive));
        captive.setItemSlot(EquipmentSlot.LEGS, lockedChainmailLegs(captive));
        captive.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
    }

    /** Pose l'équipement forcé : rend l'armure d'origine + équipe cuivre/fers verrouillés. */
    public static void apply(ServerPlayer captive) {
        // 1) Sauvegarde + restitution de l'armure d'origine
        ItemStack head = captive.getItemBySlot(EquipmentSlot.HEAD).copy();
        ItemStack chest = captive.getItemBySlot(EquipmentSlot.CHEST).copy();
        ItemStack legs = captive.getItemBySlot(EquipmentSlot.LEGS).copy();
        ItemStack feet = captive.getItemBySlot(EquipmentSlot.FEET).copy();
        CaptiveStateManager.update(captive, data ->
                data.withArmorBackup(Optional.of(new ArmorBackup(head, chest, legs, feet))));
        giveBack(captive, captive.getItemBySlot(EquipmentSlot.HEAD));
        giveBack(captive, captive.getItemBySlot(EquipmentSlot.CHEST));
        giveBack(captive, captive.getItemBySlot(EquipmentSlot.LEGS));
        giveBack(captive, captive.getItemBySlot(EquipmentSlot.FEET));

        // 2) Équipement forcé (pas de casque — le visage reste découvert)
        captive.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        captive.setItemSlot(EquipmentSlot.CHEST, lockedChestplate(captive));
        captive.setItemSlot(EquipmentSlot.LEGS, lockedLeggings(captive));
        captive.setItemSlot(EquipmentSlot.FEET, lockedShackles(captive));
    }

    /** Retire toutes les pièces verrouillées (libération / évasion). */
    public static void strip(ServerPlayer player) {
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (isLocked(player.getItemBySlot(slot))) {
                player.setItemSlot(slot, ItemStack.EMPTY);
            }
        }
        // Purge d'éventuelles copies verrouillées trimballées dans l'inventaire
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (isLocked(player.getInventory().getItem(i))) {
                player.getInventory().setItem(i, ItemStack.EMPTY);
            }
        }
    }

    private static void giveBack(ServerPlayer player, ItemStack stack) {
        if (!stack.isEmpty()) {
            ItemStack copy = stack.copy();
            if (!player.getInventory().add(copy)) {
                player.drop(copy, false);
            }
        }
    }
}
