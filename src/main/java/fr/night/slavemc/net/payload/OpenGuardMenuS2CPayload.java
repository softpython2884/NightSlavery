package fr.night.slavemc.net.payload;

import fr.night.slavemc.SlaveMC;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C : ouvre/rafraîchit le panneau de contrôle d'un garde. */
public record OpenGuardMenuS2CPayload(
        int entityId,
        String name,
        byte guardMode,
        int waypointCount,
        boolean patrolLoop
) implements CustomPacketPayload {
    public static final Type<OpenGuardMenuS2CPayload> TYPE = new Type<>(SlaveMC.id("open_guard_menu"));

    public static final StreamCodec<ByteBuf, OpenGuardMenuS2CPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpenGuardMenuS2CPayload::entityId,
            ByteBufCodecs.STRING_UTF8, OpenGuardMenuS2CPayload::name,
            ByteBufCodecs.BYTE, OpenGuardMenuS2CPayload::guardMode,
            ByteBufCodecs.VAR_INT, OpenGuardMenuS2CPayload::waypointCount,
            ByteBufCodecs.BOOL, OpenGuardMenuS2CPayload::patrolLoop,
            OpenGuardMenuS2CPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
