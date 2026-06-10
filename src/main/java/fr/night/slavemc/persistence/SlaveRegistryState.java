package fr.night.slavemc.persistence;

import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Registre monde (SavedData, stocké sur l'overworld) : l'index global
 * propriétaire → captifs. Sert au tableau de bord et aux requêtes inverses
 * « qui me possède ? » quand l'attachment de l'entité n'est pas accessible.
 *
 * Cohérence : NE JAMAIS écrire ici directement — toutes les transitions passent
 * par {@link fr.night.slavemc.state.CaptiveStateManager}, qui écrit l'attachment
 * ET ce registre au même endroit.
 *
 * Sera étendu dans les phases suivantes : ancres (P6), cages (P4), groupes de
 * chaîne (P6), refs marché (P15).
 */
public class SlaveRegistryState extends SavedData {
    /** owner UUID -> (captive UUID -> ref). */
    private final Map<UUID, Map<UUID, CaptiveRef>> captivesByOwner = new HashMap<>();
    /** Index inverse reconstruit (non sérialisé) : captive UUID -> owner UUID. */
    private final Map<UUID, UUID> ownerByCaptive = new HashMap<>();

    public SlaveRegistryState() {
    }

    private SlaveRegistryState(Map<UUID, List<CaptiveRef>> serialized) {
        serialized.forEach((owner, refs) -> {
            Map<UUID, CaptiveRef> byId = new HashMap<>();
            for (CaptiveRef ref : refs) {
                byId.put(ref.id(), ref);
                ownerByCaptive.put(ref.id(), owner);
            }
            captivesByOwner.put(owner, byId);
        });
    }

    private Map<UUID, List<CaptiveRef>> toSerializedForm() {
        Map<UUID, List<CaptiveRef>> out = new HashMap<>();
        captivesByOwner.forEach((owner, byId) -> out.put(owner, List.copyOf(byId.values())));
        return out;
    }

    public static final Codec<SlaveRegistryState> CODEC =
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, CaptiveRef.CODEC.listOf())
                    .xmap(SlaveRegistryState::new, SlaveRegistryState::toSerializedForm);

    // VERIFY(1.21.11): signature exacte de SavedDataType (factory/codec contextuels).
    // Si le constructeur diffère, seul ce bloc change — l'API publique de la classe est stable.
    public static final SavedDataType<SlaveRegistryState> TYPE = new SavedDataType<>(
            "slavemc_registry",
            context -> new SlaveRegistryState(),
            context -> CODEC,
            null
    );

    public static SlaveRegistryState get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    // ------------------------------------------------------------------
    // Mutations (appelées uniquement par CaptiveStateManager)
    // ------------------------------------------------------------------

    public void registerCaptive(UUID owner, CaptiveRef ref) {
        // Un captif n'a qu'un seul propriétaire : on retire toute entrée préalable.
        unregisterCaptive(ref.id());
        captivesByOwner.computeIfAbsent(owner, k -> new HashMap<>()).put(ref.id(), ref);
        ownerByCaptive.put(ref.id(), owner);
        setDirty();
    }

    public void unregisterCaptive(UUID captiveId) {
        UUID previousOwner = ownerByCaptive.remove(captiveId);
        if (previousOwner != null) {
            Map<UUID, CaptiveRef> byId = captivesByOwner.get(previousOwner);
            if (byId != null) {
                byId.remove(captiveId);
                if (byId.isEmpty()) {
                    captivesByOwner.remove(previousOwner);
                }
            }
            setDirty();
        }
    }

    // ------------------------------------------------------------------
    // Requêtes
    // ------------------------------------------------------------------

    public List<CaptiveRef> getCaptivesOf(UUID owner) {
        Map<UUID, CaptiveRef> byId = captivesByOwner.get(owner);
        return byId == null ? List.of() : List.copyOf(byId.values());
    }

    public Optional<UUID> getOwnerOf(UUID captiveId) {
        return Optional.ofNullable(ownerByCaptive.get(captiveId));
    }

    public Optional<CaptiveRef> getRef(UUID captiveId) {
        UUID owner = ownerByCaptive.get(captiveId);
        if (owner == null) {
            return Optional.empty();
        }
        Map<UUID, CaptiveRef> byId = captivesByOwner.get(owner);
        return byId == null ? Optional.empty() : Optional.ofNullable(byId.get(captiveId));
    }
}
