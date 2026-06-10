package fr.night.slavemc.menu;

import fr.night.slavemc.economy.MarketService;
import fr.night.slavemc.registry.ModBlocks;
import fr.night.slavemc.registry.ModItems;
import fr.night.slavemc.registry.ModMenus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Marché d'esclaves : 2 slots d'entrée (avis de recherche, clé d'esclave) + les
 * boutons « Revendre » (bouton 0) et « Vendre le captif » (bouton 1), traités
 * côté serveur via clickMenuButton. Les items en cours sont rendus à la fermeture.
 */
public class SlaveMarketMenu extends AbstractContainerMenu {
    public static final int POSTER_SLOT = 0;
    public static final int KEY_SLOT = 1;
    public static final int BTN_REDEEM = 0;
    public static final int BTN_SELL = 1;

    private final ContainerLevelAccess access;
    private final Container input = new SimpleContainer(2);

    public SlaveMarketMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, ContainerLevelAccess.NULL);
    }

    public SlaveMarketMenu(int containerId, Inventory playerInventory, ContainerLevelAccess access) {
        super(ModMenus.SLAVE_MARKET, containerId);
        this.access = access;

        this.addSlot(new Slot(input, POSTER_SLOT, 44, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(ModItems.WANTED_POSTER);
            }
        });
        this.addSlot(new Slot(input, KEY_SLOT, 116, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(ModItems.SLAVE_KEY);
            }
        });

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        if (id == BTN_REDEEM) {
            MarketService.redeemPosters(serverPlayer, input);
            return true;
        }
        if (id == BTN_SELL) {
            MarketService.sellCaptive(serverPlayer, input);
            return true;
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            int invStart = 2;
            int invEnd = 2 + 36;
            if (index < invStart) {
                if (!this.moveItemStackTo(stack, invStart, invEnd, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (stack.is(ModItems.WANTED_POSTER)) {
                if (!this.moveItemStackTo(stack, POSTER_SLOT, POSTER_SLOT + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (stack.is(ModItems.SLAVE_KEY)) {
                if (!this.moveItemStackTo(stack, KEY_SLOT, KEY_SLOT + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return result;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.SLAVE_MARKET);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.access.execute((level, pos) -> this.clearContainer(player, this.input));
    }
}
