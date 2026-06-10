package fr.night.slavemc.item;

import fr.night.slavemc.net.ScepterServerHandler;
import fr.night.slavemc.net.VillagerMenuServerHandler;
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
import net.minecraft.world.level.Level;

/**
 * Sceptre d'esclavagiste :
 *  - clic droit sur UN de ses captifs → panneau de gestion individuel ;
 *  - Maj + clic droit dans le vide → tableau de bord de tous ses captifs.
 * (La gestion des villageois arrive au Bloc B.)
 */
public class SlaveScepterItem extends Item {
    public SlaveScepterItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target,
                                                  InteractionHand hand) {
        if (player.level().isClientSide() || !(player instanceof ServerPlayer owner)) {
            return InteractionResult.PASS;
        }
        // Villageois captif → panneau adapté au rôle (garde/ouvrier/prisonnier)
        if (target instanceof Villager villager) {
            if (!CaptiveStateManager.isCaptive(villager) || !CaptiveStateManager.isOwnedBy(villager, owner)) {
                owner.displayClientMessage(Component.translatable("slavemc.message.not_your_slave"), true);
                return InteractionResult.FAIL;
            }
            VillagerMenuServerHandler.openPanel(owner, villager);
            return InteractionResult.SUCCESS;
        }
        // Joueur captif → panneau joueur
        if (!(target instanceof ServerPlayer captive)) {
            return InteractionResult.PASS;
        }
        if (!CaptiveStateManager.isCaptive(captive) || !CaptiveStateManager.isOwnedBy(captive, owner)) {
            owner.displayClientMessage(Component.translatable("slavemc.message.not_your_slave"), true);
            return InteractionResult.FAIL;
        }
        ScepterServerHandler.sendSnapshot(owner, captive);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide() || !(player instanceof ServerPlayer owner)) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            ScepterServerHandler.sendDashboard(owner);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }
}
