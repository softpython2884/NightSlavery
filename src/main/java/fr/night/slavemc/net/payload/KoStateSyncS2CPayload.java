package fr.night.slavemc.net.payload;

import fr.night.slavemc.SlaveMC;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C : synchronise l'état K.O. du joueur destinataire (pilote l'overlay « À TERRE »).
 *
 * @param downed            le joueur est-il à terre ?
 * @param recoverAtTick     gameTime à partir duquel il peut se relever
 * @param autoRecoverAtTick gameTime du relevage automatique
 */
public record KoStateSyncS2CPayload(
        boolean downed,
        long recoverAtTick,
        long autoRecoverAtTick
) implements CustomPacketPayload {
    public static final Type<KoStateSyncS2CPayload> TYPE = new Type<>(SlaveMC.id("ko_state"));

    public static final StreamCodec<ByteBuf, KoStateSyncS2CPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, KoStateSyncS2CPayload::downed,
            ByteBufCodecs.VAR_LONG, KoStateSyncS2CPayload::recoverAtTick,
            ByteBufCodecs.VAR_LONG, KoStateSyncS2CPayload::autoRecoverAtTick,
            KoStateSyncS2CPayload::new
    );

    public static KoStateSyncS2CPayload recovered() {
        return new KoStateSyncS2CPayload(false, 0L, 0L);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
