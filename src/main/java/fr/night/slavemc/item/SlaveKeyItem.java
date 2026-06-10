package fr.night.slavemc.item;

import fr.night.slavemc.capture.EnslavementService;
import fr.night.slavemc.item.component.SlaveBond;
import fr.night.slavemc.registry.ModComponents;
import fr.night.slavemc.registry.ModGameRules;
import fr.night.slavemc.registry.ModItems;
import fr.night.slavemc.state.CaptiveStateManager;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Clé de l'esclave — liée à UN captif précis (SLAVE_BOND).
 *  - Le propriétaire (ou quiconque détient la clé) clic-droit le captif lié → libération.
 *  - AUTO-LIBÉRATION : si le captif récupère SA clé, clic-droit dans le vide → il se libère
 *    (gamerule slavemc:self_liberation). D'où l'intérêt de bien planquer la clé…
 */
public class SlaveKeyItem extends Item {
    public SlaveKeyItem(Item.Properties properties) {
        super(properties);
    }

    /** Fabrique la clé liée à un captif (appelée à l'asservissement). */
    public static ItemStack makeFor(ServerPlayer captive) {
        ItemStack stack = new ItemStack(ModItems.SLAVE_KEY);
        stack.set(ModComponents.SLAVE_BOND,
                new SlaveBond(captive.getUUID(), true, captive.getName().getString()));
        stack.set(DataComponents.CUSTOM_NAME,
                Component.translatable("slavemc.key.named", captive.getName().getString()));
        return stack;
    }

    /** La clé correspond-elle à cette entité ? */
    public static boolean matches(ItemStack stack, LivingEntity entity) {
        SlaveBond bond = stack.get(ModComponents.SLAVE_BOND);
        return bond != null && bond.captive().equals(entity.getUUID());
    }

    // Clic droit sur une entité : libérer le captif lié
    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target,
                                                  InteractionHand hand) {
        if (player.level().isClientSide() || !(target instanceof ServerPlayer captive)) {
            return InteractionResult.PASS;
        }
        if (!matches(stack, captive) || !CaptiveStateManager.isCaptive(captive)) {
            return InteractionResult.PASS;
        }
        EnslavementService.liberate(captive, Component.translatable("slavemc.message.freed_by",
                player.getName()));
        player.displayClientMessage(Component.translatable("slavemc.message.freed_owner",
                captive.getName()), false);
        stack.shrink(1);
        return InteractionResult.SUCCESS;
    }

    // Clic droit dans le vide : auto-libération si c'est SA clé
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide() || !(player instanceof ServerPlayer self)) {
            return InteractionResult.PASS;
        }
        if (!matches(stack, self) || !CaptiveStateManager.isCaptive(self)) {
            return InteractionResult.PASS;
        }
        if (!((ServerLevel) level).getGameRules().get(ModGameRules.SELF_LIBERATION)) {
            self.displayClientMessage(Component.translatable("slavemc.message.self_liberation_disabled"), true);
            return InteractionResult.FAIL;
        }
        EnslavementService.liberate(self, Component.translatable("slavemc.message.self_freed"));
        stack.shrink(1);
        return InteractionResult.SUCCESS;
    }
}
