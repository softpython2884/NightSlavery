package fr.night.slavemc.net.payload;

import fr.night.slavemc.SlaveMC;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S : action du panneau ouvrier (revalidée serveur). */
public record WorkerActionC2SPayload(int entityId, byte actionOrdinal, int value) implements CustomPacketPayload {

    public enum Action {
        SET_ANCHOR_HERE,
        SET_RADIUS,
        CYCLE_TASK,
        ADD_DEPOSIT,
        ADD_SUPPLY,
        CLEAR_DEPOSIT,
        CLEAR_SUPPLY,
        ORDER_FREE,
        ORDER_HEEL,
        ORDER_STAY,
        REFRESH
    }

    public static final Type<WorkerActionC2SPayload> TYPE = new Type<>(SlaveMC.id("worker_action"));

    public static final StreamCodec<ByteBuf, WorkerActionC2SPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WorkerActionC2SPayload::entityId,
            ByteBufCodecs.BYTE, WorkerActionC2SPayload::actionOrdinal,
            ByteBufCodecs.VAR_INT, WorkerActionC2SPayload::value,
            WorkerActionC2SPayload::new
    );

    public static WorkerActionC2SPayload of(int entityId, Action action, int value) {
        return new WorkerActionC2SPayload(entityId, (byte) action.ordinal(), value);
    }

    public Action action() {
        return Action.values()[Math.floorMod(actionOrdinal, Action.values().length)];
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
