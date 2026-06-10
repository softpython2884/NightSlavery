package fr.night.slavemc.net.payload;

import fr.night.slavemc.SlaveMC;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S : action du panneau garde (revalidée serveur). */
public record GuardActionC2SPayload(int entityId, byte actionOrdinal) implements CustomPacketPayload {

    public enum Action {
        CYCLE_MODE,
        ADD_WAYPOINT,
        CLEAR_WAYPOINTS,
        TOGGLE_LOOP,
        REFRESH
    }

    public static final Type<GuardActionC2SPayload> TYPE = new Type<>(SlaveMC.id("guard_action"));

    public static final StreamCodec<ByteBuf, GuardActionC2SPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GuardActionC2SPayload::entityId,
            ByteBufCodecs.BYTE, GuardActionC2SPayload::actionOrdinal,
            GuardActionC2SPayload::new
    );

    public static GuardActionC2SPayload of(int entityId, Action action) {
        return new GuardActionC2SPayload(entityId, (byte) action.ordinal());
    }

    public Action action() {
        return Action.values()[Math.floorMod(actionOrdinal, Action.values().length)];
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
