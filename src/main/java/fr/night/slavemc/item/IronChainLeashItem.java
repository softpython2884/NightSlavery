package fr.night.slavemc.item;

import fr.night.slavemc.restraint.ChainService;
import fr.night.slavemc.state.CaptiveStateManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Chaîne en fer (laisse) : clic droit sur SON esclave → l'enchaîne à soi
 * (suivi forcé, items bloqués) ; re-clic → le détache.
 * Plusieurs esclaves enchaînés = file indienne (chacun suit le précédent).
 */
public class IronChainLeashItem extends Item {
    public IronChainLeashItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target,
                                                  InteractionHand hand) {
        if (player.level().isClientSide() || !(player instanceof ServerPlayer owner)) {
            return InteractionResult.PASS;
        }
        // Villageois captif : laisse VANILLA (corde visible + traction).
        if (target instanceof Villager villager) {
            if (!CaptiveStateManager.isOwnedBy(villager, owner)) {
                owner.displayClientMessage(Component.translatable("slavemc.message.not_your_slave"), true);
                return InteractionResult.FAIL;
            }
            if (villager.isLeashed()) {
                villager.dropLeash();
                owner.displayClientMessage(Component.translatable("slavemc.message.chain_released",
                        villager.getName()), true);
            } else {
                villager.setLeashedTo(owner, true);
                owner.displayClientMessage(Component.translatable("slavemc.message.chain_attached",
                        villager.getName()), true);
            }
            return InteractionResult.SUCCESS;
        }
        if (!(target instanceof ServerPlayer captive)) {
            return InteractionResult.PASS;
        }
        if (!CaptiveStateManager.isCaptive(captive) || !CaptiveStateManager.isOwnedBy(captive, owner)) {
            owner.displayClientMessage(Component.translatable("slavemc.message.not_your_slave"), true);
            return InteractionResult.FAIL;
        }
        ChainService.toggleChain(owner, captive);
        return InteractionResult.SUCCESS;
    }
}
