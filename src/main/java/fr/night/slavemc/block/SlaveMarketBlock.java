package fr.night.slavemc.block;

import fr.night.slavemc.economy.MarketService;
import fr.night.slavemc.menu.SlaveMarketMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Bloc marché d'esclaves : clic droit (émeraudes) → achat d'un esclave ; main vide → menu de revente. */
public class SlaveMarketBlock extends Block {
    private static final Component TITLE = Component.translatable("slavemc.menu.slave_market");

    public SlaveMarketBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Items.EMERALD)) {
            // PAS d'émeraudes → on laisse retomber sur useWithoutItem (menu de revente).
            // ATTENTION : en 1.21.11 il FAUT TRY_WITH_EMPTY_HAND (PASS n'ouvre pas le menu).
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            MarketService.buySlave(serverPlayer, (ServerLevel) level, pos);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(new SimpleMenuProvider(
                    (id, inv, p) -> new SlaveMarketMenu(id, inv, ContainerLevelAccess.create(level, pos)),
                    TITLE));
        }
        return InteractionResult.SUCCESS;
    }
}
