package fr.night.slavemc.net.payload;

import fr.night.slavemc.SlaveMC;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C : ouvre/rafraîchit le panneau d'un ouvrier villageois. */
public record OpenWorkerMenuS2CPayload(
        int entityId,
        String name,
        byte taskType,
        int energy,
        byte status,
        int depositCount,
        int supplyCount,
        int radius,
        boolean hasAnchor
) implements CustomPacketPayload {
    public static final Type<OpenWorkerMenuS2CPayload> TYPE = new Type<>(SlaveMC.id("open_worker_menu"));

    public static final StreamCodec<ByteBuf, OpenWorkerMenuS2CPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpenWorkerMenuS2CPayload::entityId,
            ByteBufCodecs.STRING_UTF8, OpenWorkerMenuS2CPayload::name,
            ByteBufCodecs.BYTE, OpenWorkerMenuS2CPayload::taskType,
            ByteBufCodecs.VAR_INT, OpenWorkerMenuS2CPayload::energy,
            ByteBufCodecs.BYTE, OpenWorkerMenuS2CPayload::status,
            ByteBufCodecs.VAR_INT, OpenWorkerMenuS2CPayload::depositCount,
            ByteBufCodecs.VAR_INT, OpenWorkerMenuS2CPayload::supplyCount,
            ByteBufCodecs.VAR_INT, OpenWorkerMenuS2CPayload::radius,
            ByteBufCodecs.BOOL, OpenWorkerMenuS2CPayload::hasAnchor,
            OpenWorkerMenuS2CPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
