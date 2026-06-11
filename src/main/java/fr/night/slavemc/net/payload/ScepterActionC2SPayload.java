package fr.night.slavemc.net.payload;

import fr.night.slavemc.SlaveMC;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

/**
 * C2S : une action du panneau de gestion. LE packet le plus sensible du mod —
 * le serveur revalide TOUT (propriété réelle, proximité, valeurs clampées)
 * dans ScepterServerHandler.
 */
public record ScepterActionC2SPayload(UUID target, byte actionOrdinal, int value) implements CustomPacketPayload {

    /** Les actions possibles depuis le panneau. */
    public enum Action {
        TOGGLE_BOULET,
        TOGGLE_WEAPONS,
        TOGGLE_HEAVY_BOULET,
        TOGGLE_CHAIN,
        SET_MAX_DISTANCE,
        SET_ANCHOR_HERE,
        CLEAR_ANCHOR,
        OPEN_INVENTORY,
        FREE,
        IMPRISON,
        MAKE_SLAVE,
        ORDER_FREE,
        ORDER_HEEL,
        ORDER_STAY,
        REFRESH
    }

    public static final Type<ScepterActionC2SPayload> TYPE = new Type<>(SlaveMC.id("scepter_action"));

    public static final StreamCodec<ByteBuf, ScepterActionC2SPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, ScepterActionC2SPayload::target,
            ByteBufCodecs.BYTE, ScepterActionC2SPayload::actionOrdinal,
            ByteBufCodecs.VAR_INT, ScepterActionC2SPayload::value,
            ScepterActionC2SPayload::new
    );

    public static ScepterActionC2SPayload of(UUID target, Action action, int value) {
        return new ScepterActionC2SPayload(target, (byte) action.ordinal(), value);
    }

    public Action action() {
        return Action.values()[Math.floorMod(this.actionOrdinal, Action.values().length)];
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
