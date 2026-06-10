package fr.night.slavemc.item;

import fr.night.slavemc.capture.CapturePipeline;
import fr.night.slavemc.ko.KoManager;
import fr.night.slavemc.registry.ModGameRules;
import fr.night.slavemc.state.CaptiveStateManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Chaînes d'esclave : utilisées sur un joueur À TERRE, elles démarrent la
 * tentative de capture (le joueur doit ensuite être maintenu en cage).
 * (La capture de villageois arrive au Bloc B.)
 */
public class SlaveChainsItem extends Item {
    public SlaveChainsItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target,
                                                  InteractionHand hand) {
        if (player.level().isClientSide()
                || !(player instanceof ServerPlayer owner)
                || !(target instanceof ServerPlayer victim)) {
            return InteractionResult.PASS;
        }
        if (!((ServerLevel) player.level()).getGameRules().get(ModGameRules.ENABLE_PLAYER_SLAVERY)) {
            return InteractionResult.PASS;
        }
        if (CaptiveStateManager.isCaptive(victim) || CapturePipeline.isPending(victim)) {
            owner.displayClientMessage(Component.translatable("slavemc.message.already_captive"), true);
            return InteractionResult.FAIL;
        }
        if (!KoManager.isDowned(victim)) {
            owner.displayClientMessage(Component.translatable("slavemc.message.target_not_downed"), true);
            return InteractionResult.FAIL;
        }
        CapturePipeline.beginPending(owner, victim);
        player.level().playSound(null, victim.blockPosition(),
                SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.0F, 0.8F);
        return InteractionResult.SUCCESS;
    }
}
