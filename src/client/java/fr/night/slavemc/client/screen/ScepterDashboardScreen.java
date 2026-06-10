package fr.night.slavemc.client.screen;

import fr.night.slavemc.net.payload.ScepterDashboardS2CPayload;
import fr.night.slavemc.state.CaptiveState;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Tableau de bord : la liste de tous les captifs du joueur (lecture seule v1 —
 * la gestion individuelle se fait au sceptre, près du captif).
 */
public class ScepterDashboardScreen extends Screen {
    private final List<ScepterDashboardS2CPayload.Entry> entries;

    public ScepterDashboardScreen(List<ScepterDashboardS2CPayload.Entry> entries) {
        super(Component.translatable("slavemc.screen.dashboard.title"));
        this.entries = entries;
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.close"),
                b -> this.onClose()).bounds(this.width / 2 - 75, this.height - 32, 150, 20).build());
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, 16, 0xFFFFFFFF);
        if (entries.isEmpty()) {
            guiGraphics.drawCenteredString(this.font,
                    Component.translatable("slavemc.screen.dashboard.empty"), this.width / 2, 60, 0xFF888888);
            return;
        }
        int y = 44;
        for (ScepterDashboardS2CPayload.Entry entry : entries) {
            if (y > this.height - 48) {
                guiGraphics.drawCenteredString(this.font, Component.literal("…"), this.width / 2, y, 0xFF888888);
                break;
            }
            CaptiveState state = CaptiveState.values()[Math.floorMod(entry.stateOrdinal(), CaptiveState.values().length)];
            Component line = Component.literal(entry.online() ? "● " : "○ ")
                    .withStyle(s -> s.withColor(entry.online() ? 0x55FF55 : 0x777777))
                    .append(Component.literal(entry.name() + " ").withStyle(s -> s.withColor(0xFFFFFF)))
                    .append(Component.translatable(entry.isPlayer() ? "slavemc.dashboard.player" : "slavemc.dashboard.villager")
                            .withStyle(s -> s.withColor(0xAAAAAA)))
                    .append(Component.literal(" — ").withStyle(s -> s.withColor(0x777777)))
                    .append(Component.translatable("slavemc.state." + state.getSerializedName())
                            .withStyle(s -> s.withColor(state == CaptiveState.ENSLAVED ? 0xFFAA00 : 0xFF5555)));
            guiGraphics.drawCenteredString(this.font, line, this.width / 2, y, 0xFFFFFFFF);
            y += 14;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
