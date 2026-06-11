package fr.night.slavemc.client.screen;

import fr.night.slavemc.net.payload.CaptiveSnapshot;
import fr.night.slavemc.net.payload.ScepterActionC2SPayload;
import fr.night.slavemc.net.payload.ScepterActionC2SPayload.Action;
import fr.night.slavemc.state.CaptiveState;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Panneau de gestion d'un captif (pur écran client : aucun slot d'item).
 * Chaque bouton envoie une action C2S validée serveur ; le serveur répond avec
 * un snapshot frais qui ré-ouvre l'écran à jour.
 */
public class ScepterManageScreen extends Screen {
    private final CaptiveSnapshot snapshot;

    public ScepterManageScreen(CaptiveSnapshot snapshot) {
        super(Component.translatable("slavemc.screen.manage.title", snapshot.name()));
        this.snapshot = snapshot;
    }

    /** L'écran courant gère-t-il ce même captif ? (pour le rafraîchissement) */
    public boolean isFor(java.util.UUID captiveId) {
        return this.snapshot.id().equals(captiveId);
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int y0 = 56;
        int w = 150;
        int h = 20;
        int gap = 24;
        int left = cx - w - 5;
        int right = cx + 5;

        // --- Colonne gauche : contraintes (toggles) ---
        int y = y0;
        addRenderableWidget(Button.builder(toggleLabel("slavemc.btn.boulet", snapshot.flags().bouletOn()),
                b -> send(Action.TOGGLE_BOULET, 0)).bounds(left, y, w, h).build());
        y += gap;
        addRenderableWidget(Button.builder(toggleLabel("slavemc.btn.weapons", snapshot.flags().weaponsAllowed()),
                b -> send(Action.TOGGLE_WEAPONS, 0)).bounds(left, y, w, h).build());
        y += gap;
        addRenderableWidget(Button.builder(toggleLabel("slavemc.btn.heavy_boulet", snapshot.flags().heavyBoulet()),
                b -> send(Action.TOGGLE_HEAVY_BOULET, 0)).bounds(left, y, w, h).build());
        y += gap;
        addRenderableWidget(Button.builder(toggleLabel("slavemc.btn.chain", snapshot.flags().chainedToOwner()),
                b -> send(Action.TOGGLE_CHAIN, 0)).bounds(left, y, w, h).build());
        y += gap;
        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.dist_minus"),
                b -> send(Action.SET_MAX_DISTANCE, (int) snapshot.maxDistance() - 50))
                .bounds(left, y, w / 2 - 2, h).build());
        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.dist_plus"),
                b -> send(Action.SET_MAX_DISTANCE, (int) snapshot.maxDistance() + 50))
                .bounds(left + w / 2 + 2, y, w / 2 - 2, h).build());

        // --- Colonne droite : ancre, inventaire, état ---
        y = y0;
        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.anchor_here"),
                b -> send(Action.SET_ANCHOR_HERE, 0)).bounds(right, y, w, h).build());
        y += gap;
        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.anchor_clear"),
                b -> send(Action.CLEAR_ANCHOR, 0)).bounds(right, y, w, h).build());
        y += gap;
        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.inventory"),
                b -> send(Action.OPEN_INVENTORY, 0)).bounds(right, y, w, h).build());
        y += gap;
        if (snapshot.state() == CaptiveState.ENSLAVED) {
            addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.imprison"),
                    b -> send(Action.IMPRISON, 0)).bounds(right, y, w, h).build());
        } else if (snapshot.state() == CaptiveState.IMPRISONED) {
            addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.make_slave"),
                    b -> send(Action.MAKE_SLAVE, 0)).bounds(right, y, w, h).build());
        }
        y += gap;
        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.free").withStyle(s -> s.withColor(0xFF5555)),
                b -> {
                    send(Action.FREE, 0);
                    this.onClose();
                }).bounds(right, y, w, h).build());

        // --- Ordres (esclave uniquement) : Libre / Au pied / Reste ici ---
        if (snapshot.state() == CaptiveState.ENSLAVED) {
            int oy = y0 + 6 * gap;
            int total = w * 2 + 10;
            int bw = (total - 8) / 3;
            addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.order_free"),
                    b -> send(Action.ORDER_FREE, 0)).bounds(left, oy, bw, h).build());
            addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.order_heel"),
                    b -> send(Action.ORDER_HEEL, 0)).bounds(left + bw + 4, oy, bw, h).build());
            addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.order_stay"),
                    b -> send(Action.ORDER_STAY, 0)).bounds(left + 2 * (bw + 4), oy, bw, h).build());
        }

        // --- Fermer ---
        addRenderableWidget(Button.builder(Component.translatable("slavemc.btn.close"),
                b -> this.onClose()).bounds(cx - 75, this.height - 32, 150, h).build());
    }

    private void send(Action action, int value) {
        ClientPlayNetworking.send(ScepterActionC2SPayload.of(snapshot.id(), action, value));
    }

    private static Component toggleLabel(String key, boolean on) {
        return Component.translatable(key).append(" : ")
                .append(Component.translatable(on ? "slavemc.on" : "slavemc.off"));
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, 16, 0xFFFFFFFF);
        Component stateLine = Component.translatable("slavemc.screen.manage.state",
                Component.translatable("slavemc.state." + snapshot.state().getSerializedName()));
        guiGraphics.drawCenteredString(this.font, stateLine, this.width / 2, 30, 0xFFAAAAAA);
        Component distLine = Component.translatable("slavemc.screen.manage.dist",
                (int) snapshot.maxDistance(), snapshot.escapeProgress());
        guiGraphics.drawCenteredString(this.font, distLine, this.width / 2, 42, 0xFFAAAAAA);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
