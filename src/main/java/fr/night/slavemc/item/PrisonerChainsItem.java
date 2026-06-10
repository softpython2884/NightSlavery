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
 * Chaînes de prisonnier : sur un joueur À TERRE, l'emprisonnent IMMÉDIATEMENT
 * (pas de cage requise, pas d'armure forcée) — il ne peut plus rien faire.
 * Le geôlier reçoit la clé. C'est la détention, pas l'esclavage.
 */
public class PrisonerChainsItem extends Item {
    public PrisonerChainsItem(Item.Properties properties) {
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
        KoManager.recover(victim);
        fr.night.slavemc.capture.PlayerPrison.imprison(victim, owner.getUUID());

        // La clé du prisonnier pour le geôlier
        ItemStack key = SlaveKeyItem.makeFor(victim);
        if (!owner.getInventory().add(key)) {
            owner.drop(key, false);
        }
        victim.displayClientMessage(Component.translatable("slavemc.message.imprisoned_target",
                owner.getName()), false);
        owner.displayClientMessage(Component.translatable("slavemc.message.imprison_owner",
                victim.getName()), false);
        player.level().playSound(null, victim.blockPosition(),
                SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.0F, 0.6F);
        return InteractionResult.SUCCESS;
    }
}
