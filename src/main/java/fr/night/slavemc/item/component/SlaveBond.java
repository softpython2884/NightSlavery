package fr.night.slavemc.item.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.UUID;

/**
 * Data component : lie un objet (Clé de l'esclave, chaînes…) à un captif précis.
 *
 * @param captive     UUID de l'entité captive
 * @param isPlayer    true = joueur, false = villageois
 * @param captiveName nom du captif au moment du lien (tooltip)
 */
public record SlaveBond(
        UUID captive,
        boolean isPlayer,
        String captiveName
) {
    public static final Codec<SlaveBond> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("captive").forGetter(SlaveBond::captive),
            Codec.BOOL.fieldOf("is_player").forGetter(SlaveBond::isPlayer),
            Codec.STRING.optionalFieldOf("name", "?").forGetter(SlaveBond::captiveName)
    ).apply(instance, SlaveBond::new));

    public static final StreamCodec<ByteBuf, SlaveBond> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, SlaveBond::captive,
            ByteBufCodecs.BOOL, SlaveBond::isPlayer,
            ByteBufCodecs.STRING_UTF8, SlaveBond::captiveName,
            SlaveBond::new
    );
}
