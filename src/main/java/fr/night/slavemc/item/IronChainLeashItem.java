package fr.night.slavemc.item;

import fr.night.slavemc.restraint.ChainService;
import fr.night.slavemc.state.CaptiveStateManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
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
        if (player.level().isClientSide()
                || !(player instanceof ServerPlayer owner)
                || !(target instanceof ServerPlayer captive)) {
            return InteractionResult.PASS;
        }
        if (!CaptiveStateManager.isEnslaved(captive) || !CaptiveStateManager.isOwnedBy(captive, owner)) {
            owner.displayClientMessage(Component.translatable("slavemc.message.not_your_slave"), true);
            return InteractionResult.FAIL;
        }
        ChainService.toggleChain(owner, captive);
        return InteractionResult.SUCCESS;
    }
}
