package fr.night.slavemc.client.screen;

import fr.night.slavemc.menu.SlaveMarketMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Écran du marché : 2 slots (avis, clé) + boutons Revendre / Vendre. Fond dessiné (pas de texture GUI). */
public class SlaveMarketScreen extends AbstractContainerScreen<SlaveMarketMenu> {
    public SlaveMarketScreen(SlaveMarketMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.redeem"),
                b -> click(SlaveMarketMenu.BTN_REDEEM)).bounds(leftPos + 30, topPos + 54, 54, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.sell"),
                b -> click(SlaveMarketMenu.BTN_SELL)).bounds(leftPos + 102, topPos + 54, 54, 18).build());
    }

    private void click(int id) {
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFFC6C6C6);
        g.fill(x + 4, y + 4, x + imageWidth - 4, y + imageHeight - 4, 0xFF8B8B8B);
        drawSlot(g, x + 44, y + 35);
        drawSlot(g, x + 116, y + 35);
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlot(g, x + 8 + col * 18, y + 84 + row * 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            drawSlot(g, x + 8 + col * 18, y + 142);
        }
    }

    private void drawSlot(GuiGraphics g, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF373737);
        g.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
