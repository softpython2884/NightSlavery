package fr.night.slavemc.net.payload;

import fr.night.slavemc.SlaveMC;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S : Ctrl+clic droit sur un joueur → demande de portage (bascule). Revalidé serveur. */
public record CarryC2SPayload(int entityId) implements CustomPacketPayload {

    public static final Type<CarryC2SPayload> TYPE = new Type<>(SlaveMC.id("carry"));

    public static final StreamCodec<ByteBuf, CarryC2SPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CarryC2SPayload::entityId,
            CarryC2SPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
