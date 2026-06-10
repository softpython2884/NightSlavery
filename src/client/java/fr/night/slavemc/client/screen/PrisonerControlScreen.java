package fr.night.slavemc.client.screen;

import fr.night.slavemc.entity.data.PrisonMode;
import fr.night.slavemc.net.payload.OpenPrisonerMenuS2CPayload;
import fr.night.slavemc.net.payload.PrisonerActionC2SPayload;
import fr.night.slavemc.net.payload.PrisonerActionC2SPayload.Action;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Panneau d'un prisonnier villageois (mode de production + coffre de sortie). */
public class PrisonerControlScreen extends Screen {
    private final OpenPrisonerMenuS2CPayload data;

    public PrisonerControlScreen(OpenPrisonerMenuS2CPayload data) {
        super(Component.translatable("slavemc.screen.prisoner.title", data.name()));
        this.data = data;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int w = 200;
        int h = 20;
        int x = cx - w / 2;
        int y = 70;

        PrisonMode mode = PrisonMode.values()[Math.floorMod(data.prisonMode(), PrisonMode.values().length)];
        addRenderableWidget(Button.builder(
                Component.translatable("slavemc.btn.prison_mode")
                        .append(" : ").append(Component.translatable("slavemc.prisonmode." + mode.getSerializedName())),
                b -> send(Action.CYCLE_MODE)).bounds(x, y, w, h).build());
        y += 26;
        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.set_output"),
                b -> send(Action.SET_OUTPUT)).bounds(x, y, w, h).build());
        y += 26;
        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.clear_output"),
                b -> send(Action.CLEAR_OUTPUT)).bounds(x, y, w, h).build());

        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.close"),
                b -> this.onClose()).bounds(cx - 75, this.height - 32, 150, h).build());
    }

    private void send(Action action) {
        ClientPlayNetworking.send(PrisonerActionC2SPayload.of(data.entityId(), action));
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, 20, 0xFFFFFFFF);
        Component info = Component.translatable("slavemc.screen.prisoner.info",
                data.posterTier(),
                Component.translatable(data.hasOutput() ? "slavemc.yes" : "slavemc.no"));
        guiGraphics.drawCenteredString(this.font, info, this.width / 2, 44, 0xFFAAAAAA);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
