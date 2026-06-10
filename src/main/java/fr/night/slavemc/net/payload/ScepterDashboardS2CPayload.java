package fr.night.slavemc.net.payload;

import fr.night.slavemc.SlaveMC;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;
import java.util.UUID;

/** S2C : le tableau de bord — la liste de TOUS les captifs du joueur. */
public record ScepterDashboardS2CPayload(List<Entry> entries) implements CustomPacketPayload {

    /** Une ligne du tableau de bord. */
    public record Entry(UUID id, String name, byte stateOrdinal, boolean isPlayer, boolean online) {
        public static final StreamCodec<ByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Entry::id,
                ByteBufCodecs.STRING_UTF8, Entry::name,
                ByteBufCodecs.BYTE, Entry::stateOrdinal,
                ByteBufCodecs.BOOL, Entry::isPlayer,
                ByteBufCodecs.BOOL, Entry::online,
                Entry::new
        );
    }

    public static final Type<ScepterDashboardS2CPayload> TYPE = new Type<>(SlaveMC.id("scepter_dashboard"));

    public static final StreamCodec<ByteBuf, ScepterDashboardS2CPayload> STREAM_CODEC =
            Entry.STREAM_CODEC.apply(ByteBufCodecs.list())
                    .map(ScepterDashboardS2CPayload::new, ScepterDashboardS2CPayload::entries);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
