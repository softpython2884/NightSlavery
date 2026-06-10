package fr.night.slavemc.net.payload;

import fr.night.slavemc.SlaveMC;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C : le joueur destinataire est-il enfermé dans une cage ? (pilote l'overlay barreaux) */
public record CagedSyncS2CPayload(boolean caged) implements CustomPacketPayload {
    public static final Type<CagedSyncS2CPayload> TYPE = new Type<>(SlaveMC.id("caged_state"));

    public static final StreamCodec<ByteBuf, CagedSyncS2CPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, CagedSyncS2CPayload::caged,
            CagedSyncS2CPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
