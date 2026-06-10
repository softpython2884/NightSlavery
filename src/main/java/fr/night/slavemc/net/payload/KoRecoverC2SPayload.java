package fr.night.slavemc.net.payload;

import fr.night.slavemc.SlaveMC;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * C2S : le joueur K.O. demande à se relever (touche saut).
 * Validation serveur : doit être à terre ET le délai de relevage doit être écoulé.
 */
public record KoRecoverC2SPayload() implements CustomPacketPayload {
    public static final KoRecoverC2SPayload INSTANCE = new KoRecoverC2SPayload();
    public static final Type<KoRecoverC2SPayload> TYPE = new Type<>(SlaveMC.id("ko_recover"));
    public static final StreamCodec<ByteBuf, KoRecoverC2SPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
