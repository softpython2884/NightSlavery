package fr.night.slavemc.mixin;

import fr.night.slavemc.restraint.ForcedEquipment;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Couche 2 du verrou d'équipement : aucun slot contenant une pièce marquée
 * SLAVE_LOCKED ne peut être vidé via l'inventaire (clic, shift-clic, échange).
 * (Couche 1 = Binding Curse vanilla ; couche 3 = re-pose tick EquipmentGuard.)
 */
@Mixin(Slot.class)
public abstract class SlotMayPickupMixin {

    @Shadow
    public abstract ItemStack getItem();

    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void slavemc$lockSlaveGear(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (ForcedEquipment.isLocked(this.getItem())) {
            cir.setReturnValue(false);
        }
    }
}
