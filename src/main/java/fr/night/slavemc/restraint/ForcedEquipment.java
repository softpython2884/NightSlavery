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
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false); // pas de scintillement visible
        stack.set(ModComponents.SLAVE_LOCKED, Unit.INSTANCE);
        return stack;
    }

    public static ItemStack lockedChestplate(ServerPlayer context) {
        return lock(new ItemStack(ModItems.SLAVE_VEST), context); // plastron esclave (cuivre + chaînes)
    }

    /** Collier d'esclave (casque) rendu via slavecoup.png. */
    public static ItemStack lockedCollar(ServerPlayer context) {
        return lock(new ItemStack(ModItems.SLAVE_COLLAR), context);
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
        return lock(new ItemStack(ModItems.PRISONER_VEST), context); // plastron prisonnier (chaînes)
    }

    public static ItemStack lockedChainmailLegs(ServerPlayer context) {
        return lock(new ItemStack(Items.CHAINMAIL_LEGGINGS), context);
    }

    /** Bracelet d'enchaînement verrouillé (affiché dans les mains d'un captif menotté). */
    public static ItemStack lockedManacles(ServerPlayer context) {
        return lock(new ItemStack(ModItems.MANACLES), context);
    }

    /** Met (ou retire) le bracelet d'enchaînement dans LES DEUX mains du captif. */
    public static void setHandsManacled(ServerPlayer captive, boolean on) {
        if (on) {
            ItemStack main = captive.getItemBySlot(EquipmentSlot.MAINHAND);
            ItemStack off = captive.getItemBySlot(EquipmentSlot.OFFHAND);
            if (isGenuine(main)) {
                giveBack(captive, main);
            }
            if (isGenuine(off)) {
                giveBack(captive, off);
            }
            captive.setItemSlot(EquipmentSlot.MAINHAND, lockedManacles(captive));
            captive.setItemSlot(EquipmentSlot.OFFHAND, lockedManacles(captive));
        } else {
            if (isLocked(captive.getItemBySlot(EquipmentSlot.MAINHAND))) {
                captive.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            }
            if (isLocked(captive.getItemBySlot(EquipmentSlot.OFFHAND))) {
                captive.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            }
            // Purge toutes les copies verrouillées dupliquées dans l'inventaire (scroll de hotbar)
            // → les bracelets disparaissent quand le captif n'est plus enchaîné.
            var inventory = captive.getInventory();
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                ItemStack slot = inventory.getItem(i);
                if (slot.is(ModItems.MANACLES) && isLocked(slot)) {
                    inventory.setItem(i, ItemStack.EMPTY);
                }
            }
        }
    }

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private static boolean isGenuine(ItemStack stack) {
        return !stack.isEmpty() && !isLocked(stack);
    }

    /**
     * Vide les 4 slots d'armure avant de poser une tenue forcée :
     *  - les pièces AUTHENTIQUES (du joueur) sont rendues à l'inventaire + sauvegardées ;
     *  - nos pièces VERROUILLÉES (tenue précédente : cuivre/cotte/fers) sont JETÉES.
     * Évite le doublon cuivre↔cotte de mailles au passage prisonnier↔esclave.
     */
    private static void returnAndClearArmor(ServerPlayer captive) {
        ItemStack head = captive.getItemBySlot(EquipmentSlot.HEAD);
        ItemStack chest = captive.getItemBySlot(EquipmentSlot.CHEST);
        ItemStack legs = captive.getItemBySlot(EquipmentSlot.LEGS);
        ItemStack feet = captive.getItemBySlot(EquipmentSlot.FEET);

        // Ne sauvegarder l'armure d'origine que s'il reste des pièces authentiques
        // (= 1er équipement forcé) ; sinon on préserve la sauvegarde existante.
        if (isGenuine(head) || isGenuine(chest) || isGenuine(legs) || isGenuine(feet)) {
            CaptiveStateManager.update(captive, data -> data.withArmorBackup(Optional.of(new ArmorBackup(
                    isGenuine(head) ? head.copy() : ItemStack.EMPTY,
                    isGenuine(chest) ? chest.copy() : ItemStack.EMPTY,
                    isGenuine(legs) ? legs.copy() : ItemStack.EMPTY,
                    isGenuine(feet) ? feet.copy() : ItemStack.EMPTY))));
        }
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack current = captive.getItemBySlot(slot);
            if (isGenuine(current)) {
                giveBack(captive, current); // rendu au joueur
            }
            captive.setItemSlot(slot, ItemStack.EMPTY); // pièces verrouillées simplement jetées
        }
    }

    /** Tenue de prisonnier : cotte de mailles (plastron + jambières) + menottes en main secondaire. */
    public static void applyPrisonerOutfit(ServerPlayer captive) {
        returnAndClearArmor(captive);
        captive.setItemSlot(EquipmentSlot.CHEST, lockedChainmailChest(captive));
        captive.setItemSlot(EquipmentSlot.LEGS, lockedChainmailLegs(captive));
        setHandsManacled(captive, true); // bracelet d'enchaînement dans les 2 mains
    }

    /** Pose l'équipement forcé d'esclave : armure cuivre (plastron+jambières) + fers, sans casque. */
    public static void apply(ServerPlayer captive) {
        returnAndClearArmor(captive);
        setHandsManacled(captive, false); // l'esclave travaille : mains libres (le boulet suffit)
        captive.setItemSlot(EquipmentSlot.HEAD, lockedCollar(captive)); // collier d'esclave
        captive.setItemSlot(EquipmentSlot.CHEST, lockedChestplate(captive));
        captive.setItemSlot(EquipmentSlot.LEGS, lockedLeggings(captive));
        captive.setItemSlot(EquipmentSlot.FEET, lockedShackles(captive));
    }

    /** Retire toutes les pièces verrouillées (libération / évasion). */
    public static void strip(ServerPlayer player) {
        for (EquipmentSlot slot : new EquipmentSlot[]{
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
                EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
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
