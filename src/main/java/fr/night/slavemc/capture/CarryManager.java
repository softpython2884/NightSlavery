package fr.night.slavemc.capture;

import fr.night.slavemc.ko.KoManager;
import fr.night.slavemc.state.CaptiveStateManager;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Portage d'un joueur (Ctrl+clic droit) : on ne peut porter qu'un joueur À TERRE
 * ou son propre captif. Le porté est synchronisé sur le porteur chaque tick.
 *  - NON menotté (à terre, pas captif) : il peut se débattre (relevage K.O. à la
 *    touche Saut) → il s'échappe.
 *  - MENOTTÉ (prisonnier/esclave) : impossible de se débattre.
 *  - Le porteur dépose en s'accroupissant.
 * État transitoire (non persistant) : un relog libère le portage.
 */
public final class CarryManager {
    private CarryManager() {
    }

    private static final Map<UUID, UUID> CARRIER_TO_CARRIED = new HashMap<>();
    private static final Map<UUID, UUID> CARRIED_TO_CARRIER = new HashMap<>();
    /** Dernier tick de bascule par porteur — le clic droit entité fire 2× (interactAt+interact). */
    private static final Map<UUID, Long> LAST_TOGGLE_TICK = new HashMap<>();

    public static boolean isCarried(UUID who) {
        return CARRIED_TO_CARRIER.containsKey(who);
    }

    public static UUID carriedOf(ServerPlayer carrier) {
        return CARRIER_TO_CARRIED.get(carrier.getUUID());
    }

    /** Bascule : démarre le portage, ou le dépose si on portait déjà cette cible. */
    public static void handleToggle(ServerPlayer carrier, int targetId) {
        long now = carrier.level().getGameTime();
        Long last = LAST_TOGGLE_TICK.get(carrier.getUUID());
        if (last != null && now - last < 5L) {
            return; // anti double-fire : un seul clic = une seule bascule
        }
        LAST_TOGGLE_TICK.put(carrier.getUUID(), now);
        Entity entity = carrier.level().getEntity(targetId);
        if (!(entity instanceof ServerPlayer target) || target == carrier) {
            return;
        }
        UUID current = CARRIER_TO_CARRIED.get(carrier.getUUID());
        if (current != null) {
            if (current.equals(target.getUUID())) {
                drop(carrier);
                carrier.displayClientMessage(Component.translatable("slavemc.message.carry_drop"), true);
            } else {
                carrier.displayClientMessage(Component.translatable("slavemc.message.already_carrying"), true);
            }
            return;
        }
        if (isCarried(target.getUUID())) {
            return; // déjà porté par quelqu'un d'autre
        }
        boolean carryable = KoManager.isDowned(target) || CaptiveStateManager.isOwnedBy(target, carrier);
        if (!carryable) {
            carrier.displayClientMessage(Component.translatable("slavemc.message.carry_invalid"), true);
            return;
        }
        CARRIER_TO_CARRIED.put(carrier.getUUID(), target.getUUID());
        CARRIED_TO_CARRIER.put(target.getUUID(), carrier.getUUID());
        carrier.displayClientMessage(Component.translatable("slavemc.message.carry_start", target.getName()), true);
        target.displayClientMessage(Component.translatable("slavemc.message.carry_target"), false);
    }

    public static void drop(ServerPlayer carrier) {
        UUID carried = CARRIER_TO_CARRIED.remove(carrier.getUUID());
        if (carried != null) {
            CARRIED_TO_CARRIER.remove(carried);
        }
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(CarryManager::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            drop(handler.getPlayer());
            UUID id = handler.getPlayer().getUUID();
            UUID carrier = CARRIED_TO_CARRIER.remove(id);
            if (carrier != null) {
                CARRIER_TO_CARRIED.remove(carrier);
            }
        });
    }

    private static void tick(MinecraftServer server) {
        if (CARRIER_TO_CARRIED.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, UUID>> it = CARRIER_TO_CARRIED.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, UUID> entry = it.next();
            ServerPlayer carrier = server.getPlayerList().getPlayer(entry.getKey());
            ServerPlayer carried = server.getPlayerList().getPlayer(entry.getValue());
            if (carrier == null || carried == null) {
                CARRIED_TO_CARRIER.remove(entry.getValue());
                it.remove();
                continue;
            }
            // Évasion : non menotté et plus à terre (il s'est relevé) → il s'échappe.
            boolean cuffed = CaptiveStateManager.isCaptive(carried);
            if (!cuffed && !KoManager.isDowned(carried)) {
                CARRIED_TO_CARRIER.remove(entry.getValue());
                it.remove();
                carrier.displayClientMessage(Component.translatable("slavemc.message.carry_escaped",
                        carried.getName()), true);
                carried.displayClientMessage(Component.translatable("slavemc.message.carry_freed"), true);
                continue;
            }
            // Le porteur s'accroupit → il dépose.
            if (carrier.isShiftKeyDown()) {
                CARRIED_TO_CARRIER.remove(entry.getValue());
                it.remove();
                carrier.displayClientMessage(Component.translatable("slavemc.message.carry_drop"), true);
                continue;
            }
            // Synchro position (au niveau du porteur ; pose allongée courte → pas d'étouffement).
            carried.teleportTo(carrier.getX(), carrier.getY() + 0.3D, carrier.getZ());
            carried.setDeltaMovement(Vec3.ZERO);
            carried.fallDistance = 0.0F;
            carried.setYRot(carrier.getYRot());
        }
    }
}
