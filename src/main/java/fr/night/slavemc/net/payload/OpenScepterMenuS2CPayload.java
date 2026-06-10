package fr.night.slavemc.net.payload;

import fr.night.slavemc.SlaveMC;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C : ouvre (ou rafraîchit) le panneau de gestion d'un captif. */
public record OpenScepterMenuS2CPayload(CaptiveSnapshot snapshot) implements CustomPacketPayload {
    public static final Type<OpenScepterMenuS2CPayload> TYPE = new Type<>(SlaveMC.id("open_scepter_menu"));

    public static final StreamCodec<ByteBuf, OpenScepterMenuS2CPayload> STREAM_CODEC =
            CaptiveSnapshot.STREAM_CODEC.map(OpenScepterMenuS2CPayload::new, OpenScepterMenuS2CPayload::snapshot);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
