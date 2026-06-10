package fr.night.slavemc.net.payload;

import fr.night.slavemc.state.CaptiveData;
import fr.night.slavemc.state.CaptiveState;
import fr.night.slavemc.state.RestraintFlags;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/**
 * Projection réseau de l'état d'un captif pour les écrans du sceptre.
 * (Pas d'objets lourds : juste ce que l'UI affiche.)
 */
public record CaptiveSnapshot(
        UUID id,
        String name,
        byte stateOrdinal,
        RestraintFlags flags,
        double maxDistance,
        boolean hasAnchor,
        int escapeProgress,
        int freedomProgress
) {
    public static final StreamCodec<ByteBuf, CaptiveSnapshot> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, CaptiveSnapshot::id,
            ByteBufCodecs.STRING_UTF8, CaptiveSnapshot::name,
            ByteBufCodecs.BYTE, CaptiveSnapshot::stateOrdinal,
            RestraintFlags.STREAM_CODEC, CaptiveSnapshot::flags,
            ByteBufCodecs.DOUBLE, CaptiveSnapshot::maxDistance,
            ByteBufCodecs.BOOL, CaptiveSnapshot::hasAnchor,
            ByteBufCodecs.VAR_INT, CaptiveSnapshot::escapeProgress,
            ByteBufCodecs.VAR_INT, CaptiveSnapshot::freedomProgress,
            CaptiveSnapshot::new
    );

    public static CaptiveSnapshot of(ServerPlayer captive, CaptiveData data) {
        return new CaptiveSnapshot(
                captive.getUUID(),
                captive.getName().getString(),
                (byte) data.state().ordinal(),
                data.flags(),
                data.maxDistance(),
                data.anchor().isPresent(),
                data.escapeProgress(),
                data.freedomProgress()
        );
    }

    public CaptiveState state() {
        return CaptiveState.values()[this.stateOrdinal];
    }
}
