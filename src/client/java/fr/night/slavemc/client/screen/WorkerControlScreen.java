package fr.night.slavemc.client.screen;

import fr.night.slavemc.entity.data.WorkTaskType;
import fr.night.slavemc.entity.data.WorkerStatus;
import fr.night.slavemc.net.payload.OpenWorkerMenuS2CPayload;
import fr.night.slavemc.net.payload.WorkerActionC2SPayload;
import fr.night.slavemc.net.payload.WorkerActionC2SPayload.Action;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Panneau de contrôle d'un ouvrier villageois (écran client pur). */
public class WorkerControlScreen extends Screen {
    private final OpenWorkerMenuS2CPayload data;

    public WorkerControlScreen(OpenWorkerMenuS2CPayload data) {
        super(Component.translatable("slavemc.screen.worker.title", data.name()));
        this.data = data;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int w = 150;
        int h = 20;
        int left = cx - w - 5;
        int right = cx + 5;
        int y = 56;

        WorkTaskType task = WorkTaskType.values()[Math.floorMod(data.taskType(), WorkTaskType.values().length)];
        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.task")
                        .append(" : ").append(Component.translatable("slavemc.task." + task.getSerializedName())),
                b -> send(Action.CYCLE_TASK, 0)).bounds(left, y, w, h).build());
        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.anchor_here"),
                b -> send(Action.SET_ANCHOR_HERE, 0)).bounds(right, y, w, h).build());
        y += 24;
        addRenderableWidget(Button.builder(Component.literal("- 10"),
                b -> send(Action.SET_RADIUS, data.radius() - 10)).bounds(left, y, w / 2 - 2, h).build());
        addRenderableWidget(Button.builder(Component.literal("+ 10"),
                b -> send(Action.SET_RADIUS, data.radius() + 10)).bounds(left + w / 2 + 2, y, w / 2 - 2, h).build());
        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.add_deposit", data.depositCount()),
                b -> send(Action.ADD_DEPOSIT, 0)).bounds(right, y, w, h).build());
        y += 24;
        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.clear_deposit"),
                b -> send(Action.CLEAR_DEPOSIT, 0)).bounds(left, y, w, h).build());
        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.add_supply", data.supplyCount()),
                b -> send(Action.ADD_SUPPLY, 0)).bounds(right, y, w, h).build());
        y += 24;
        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.clear_supply"),
                b -> send(Action.CLEAR_SUPPLY, 0)).bounds(left, y, w, h).build());

        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.close"),
                b -> this.onClose()).bounds(cx - 75, this.height - 32, 150, h).build());
    }

    private void send(Action action, int value) {
        ClientPlayNetworking.send(WorkerActionC2SPayload.of(data.entityId(), action, value));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(this.font, this.title, this.width / 2, 18, 0xFFFFFFFF);
        WorkerStatus status = WorkerStatus.values()[Math.floorMod(data.status(), WorkerStatus.values().length)];
        Component line = Component.translatable("slavemc.screen.worker.info",
                data.energy(),
                Component.translatable("slavemc.status." + status.getSerializedName()),
                data.radius(),
                Component.translatable(data.hasAnchor() ? "slavemc.yes" : "slavemc.no"));
        g.drawCenteredString(this.font, line, this.width / 2, 34, 0xFFAAAAAA);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
