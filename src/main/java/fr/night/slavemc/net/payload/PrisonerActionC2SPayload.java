package fr.night.slavemc.net.payload;

import fr.night.slavemc.SlaveMC;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S : action du panneau prisonnier (revalidée serveur). */
public record PrisonerActionC2SPayload(int entityId, byte actionOrdinal) implements CustomPacketPayload {

    public enum Action {
        CYCLE_MODE,
        SET_OUTPUT,
        CLEAR_OUTPUT,
        REFRESH
    }

    public static final Type<PrisonerActionC2SPayload> TYPE = new Type<>(SlaveMC.id("prisoner_action"));

    public static final StreamCodec<ByteBuf, PrisonerActionC2SPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PrisonerActionC2SPayload::entityId,
            ByteBufCodecs.BYTE, PrisonerActionC2SPayload::actionOrdinal,
            PrisonerActionC2SPayload::new
    );

    public static PrisonerActionC2SPayload of(int entityId, Action action) {
        return new PrisonerActionC2SPayload(entityId, (byte) action.ordinal());
    }

    public Action action() {
        return Action.values()[Math.floorMod(actionOrdinal, Action.values().length)];
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
