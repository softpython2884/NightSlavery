package fr.night.slavemc.net.payload;

import fr.night.slavemc.SlaveMC;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C : ouvre/rafraîchit le panneau d'un prisonnier villageois. */
public record OpenPrisonerMenuS2CPayload(
        int entityId,
        String name,
        byte prisonMode,
        int posterTier,
        boolean hasOutput
) implements CustomPacketPayload {
    public static final Type<OpenPrisonerMenuS2CPayload> TYPE = new Type<>(SlaveMC.id("open_prisoner_menu"));

    public static final StreamCodec<ByteBuf, OpenPrisonerMenuS2CPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpenPrisonerMenuS2CPayload::entityId,
            ByteBufCodecs.STRING_UTF8, OpenPrisonerMenuS2CPayload::name,
            ByteBufCodecs.BYTE, OpenPrisonerMenuS2CPayload::prisonMode,
            ByteBufCodecs.VAR_INT, OpenPrisonerMenuS2CPayload::posterTier,
            ByteBufCodecs.BOOL, OpenPrisonerMenuS2CPayload::hasOutput,
            OpenPrisonerMenuS2CPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
