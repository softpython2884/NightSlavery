package fr.night.slavemc.net.payload;

import fr.night.slavemc.SlaveMC;
import fr.night.slavemc.state.RestraintFlags;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C : synchronise au joueur SON propre état captif (HUD, écran pause, gating).
 * Envoyé à chaque transition d'état et à la connexion.
 */
public record SlaveStateSyncS2CPayload(
        byte stateOrdinal,
        RestraintFlags flags,
        int escapeProgress,
        int freedomProgress
) implements CustomPacketPayload {
    public static final Type<SlaveStateSyncS2CPayload> TYPE = new Type<>(SlaveMC.id("slave_state"));

    public static final StreamCodec<ByteBuf, SlaveStateSyncS2CPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE, SlaveStateSyncS2CPayload::stateOrdinal,
            RestraintFlags.STREAM_CODEC, SlaveStateSyncS2CPayload::flags,
            ByteBufCodecs.VAR_INT, SlaveStateSyncS2CPayload::escapeProgress,
            ByteBufCodecs.VAR_INT, SlaveStateSyncS2CPayload::freedomProgress,
            SlaveStateSyncS2CPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
