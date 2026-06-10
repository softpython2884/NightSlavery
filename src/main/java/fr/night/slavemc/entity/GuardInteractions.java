package fr.night.slavemc.entity;

import fr.night.slavemc.entity.ai.JobAccess;
import fr.night.slavemc.restraint.Weapons;
import fr.night.slavemc.state.CaptiveStateManager;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;

/**
 * Équipement d'un garde par clic droit : le propriétaire clique son garde avec
 * une armure / une arme / un bouclier → la pièce est équipée (l'ancienne revient
 * au propriétaire). Ne se déclenche QUE pour des pièces équipables, donc sceptre,
 * clé et chaînes (qui ne sont ni armure ni arme) passent leur chemin.
 */
public final class GuardInteractions {
    private GuardInteractions() {
    }

    public static void register() {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (level.isClientSide()
                    || !(player instanceof ServerPlayer owner)
                    || !(entity instanceof Villager villager)) {
                return InteractionResult.PASS;
            }
            if (!JobAccess.getOrNone(villager).isGuard() || !CaptiveStateManager.isOwnedBy(villager, owner)) {
                return InteractionResult.PASS;
            }
            ItemStack held = owner.getItemInHand(hand);
            EquipmentSlot slot = equipSlotFor(villager, held);
            if (slot == null) {
                return InteractionResult.PASS; // pas une pièce équipable → laisse passer (sceptre, etc.)
            }
            ItemStack previous = villager.getItemBySlot(slot).copy();
            ItemStack toEquip = held.copyWithCount(1);
            villager.setItemSlot(slot, toEquip);
            villager.setDropChance(slot, 2.0F); // équipement récupérable à la mort du garde
            held.shrink(1);
            if (!previous.isEmpty() && !owner.getInventory().add(previous)) {
                owner.drop(previous, false);
            }
            owner.displayClientMessage(Component.translatable("slavemc.message.guard_equipped",
                    toEquip.getHoverName()), true);
            return InteractionResult.SUCCESS;
        });
    }

    /** Slot d'équipement si l'item est armure/arme/bouclier, sinon null. */
    private static EquipmentSlot equipSlotFor(Villager villager, ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        if (stack.has(DataComponents.BLOCKS_ATTACKS)) {
            return EquipmentSlot.OFFHAND; // bouclier
        }
        EquipmentSlot armorSlot = villager.getEquipmentSlotForItem(stack);
        if (armorSlot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) {
            return armorSlot;
        }
        if (Weapons.isWeapon(stack)) {
            return EquipmentSlot.MAINHAND;
        }
        return null;
    }
}
