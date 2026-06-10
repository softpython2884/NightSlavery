package fr.night.slavemc.client.screen;

import fr.night.slavemc.entity.data.GuardMode;
import fr.night.slavemc.net.payload.GuardActionC2SPayload;
import fr.night.slavemc.net.payload.GuardActionC2SPayload.Action;
import fr.night.slavemc.net.payload.OpenGuardMenuS2CPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Panneau de contrôle d'un garde (écran client pur ; actions C2S validées serveur). */
public class GuardControlScreen extends Screen {
    private final OpenGuardMenuS2CPayload data;

    public GuardControlScreen(OpenGuardMenuS2CPayload data) {
        super(Component.translatable("slavemc.screen.guard.title", data.name()));
        this.data = data;
    }

    public boolean isFor(int entityId) {
        return this.data.entityId() == entityId;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int w = 200;
        int h = 20;
        int x = cx - w / 2;
        int y = 60;

        GuardMode mode = GuardMode.values()[Math.floorMod(data.guardMode(), GuardMode.values().length)];
        addRenderableWidget(Button.builder(
                Component.translatable("slavemc.btn.guard_mode")
                        .append(" : ").append(Component.translatable("slavemc.guardmode." + mode.getSerializedName())),
                b -> send(Action.CYCLE_MODE)).bounds(x, y, w, h).build());
        y += 26;
        addRenderableWidget(Button.builder(
                Component.translatable("slavemc.btn.add_waypoint", data.waypointCount()),
                b -> send(Action.ADD_WAYPOINT)).bounds(x, y, w, h).build());
        y += 26;
        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.clear_waypoints"),
                b -> send(Action.CLEAR_WAYPOINTS)).bounds(x, y, w, h).build());
        y += 26;
        addRenderableWidget(Button.builder(
                Component.translatable("slavemc.btn.patrol_loop")
                        .append(" : ").append(Component.translatable(data.patrolLoop() ? "slavemc.loop" : "slavemc.pingpong")),
                b -> send(Action.TOGGLE_LOOP)).bounds(x, y, w, h).build());

        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.close"),
                b -> this.onClose()).bounds(cx - 75, this.height - 32, 150, h).build());
    }

    private void send(Action action) {
        ClientPlayNetworking.send(GuardActionC2SPayload.of(data.entityId(), action));
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, 20, 0xFFFFFFFF);
        guiGraphics.drawCenteredString(this.font, Component.translatable("slavemc.screen.guard.hint"),
                this.width / 2, 40, 0xFFAAAAAA);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
