package fr.night.slavemc.registry;

import fr.night.slavemc.SlaveMC;
import fr.night.slavemc.item.EscapeFileItem;
import fr.night.slavemc.item.IronChainLeashItem;
import fr.night.slavemc.item.PrisonerChainsItem;
import fr.night.slavemc.item.SlaveChainsItem;
import fr.night.slavemc.item.SlaveKeyItem;
import fr.night.slavemc.item.SlaveScepterItem;
import fr.night.slavemc.item.WantedPosterItem;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;

import java.util.function.Function;

/**
 * Registre central des items.
 * Pattern 1.21.2+ : l'ID doit être posé sur les Item.Properties via setId(ResourceKey)
 * AVANT la construction de l'item, puis l'item est enregistré sous la même clé.
 */
public final class ModItems {
    private ModItems() {
    }

    // P1 — les deux objets transversaux
    public static final Item SLAVE_KEY = register("slave_key",
            SlaveKeyItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

    public static final Item SLAVE_SCEPTER = register("slave_scepter",
            SlaveScepterItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

    /** Matraque de capture — assomme un joueur affaibli au lieu de le blesser (logique dans KoServerEvents). */
    public static final Item MATRAQUE = register("matraque",
            Item::new, new Item.Properties().stacksTo(1).durability(192));

    // P4 — capture
    /** Chaînes d'esclave : sur un joueur K.O., démarre la capture (cage requise ensuite). */
    public static final Item SLAVE_CHAINS = register("slave_chains",
            SlaveChainsItem::new, new Item.Properties().stacksTo(1));

    /** Asset d'équipement des fers (rendu de l'armure aux pieds). */
    public static final ResourceKey<EquipmentAsset> SHACKLES_ASSET =
            ResourceKey.create(EquipmentAssets.ROOT_ID, SlaveMC.id("shackles"));

    /** Fers aux pieds (« boulet ») : forcés dans le slot bottes de l'esclave ; visibles (equipment asset) ; usure d'évasion. */
    public static final Item FOOT_SHACKLES = register("foot_shackles",
            Item::new, new Item.Properties().stacksTo(1)
                    .component(ModComponents.ESCAPE_DAMAGE, 0)
                    .component(DataComponents.EQUIPPABLE,
                            Equippable.builder(EquipmentSlot.FEET).setAsset(SHACKLES_ASSET).build()));

    /** Assets des plastrons enchaînés (chaînes dessinées sur le torse, par l'utilisateur). */
    public static final ResourceKey<EquipmentAsset> SLAVE_BODY_ASSET =
            ResourceKey.create(EquipmentAssets.ROOT_ID, SlaveMC.id("slave_body"));
    public static final ResourceKey<EquipmentAsset> PRISON_BODY_ASSET =
            ResourceKey.create(EquipmentAssets.ROOT_ID, SlaveMC.id("prison_body"));

    /** Plastron d'esclave (cuivre + chaînes) — forcé sur le torse, rendu via slavebody.png. */
    public static final Item SLAVE_VEST = register("slave_vest",
            Item::new, new Item.Properties().stacksTo(1)
                    .component(DataComponents.EQUIPPABLE,
                            Equippable.builder(EquipmentSlot.CHEST).setAsset(SLAVE_BODY_ASSET).build()));

    /** Plastron de prisonnier (chaînes) — forcé sur le torse, rendu via prisonbody.png. */
    public static final Item PRISONER_VEST = register("prisoner_vest",
            Item::new, new Item.Properties().stacksTo(1)
                    .component(DataComponents.EQUIPPABLE,
                            Equippable.builder(EquipmentSlot.CHEST).setAsset(PRISON_BODY_ASSET).build()));

    /** Asset du collier d'esclave (rendu sur la tête/le cou). */
    public static final ResourceKey<EquipmentAsset> SLAVE_COLLAR_ASSET =
            ResourceKey.create(EquipmentAssets.ROOT_ID, SlaveMC.id("slave_coup"));

    /** Collier d'esclave (casque) — forcé sur la tête de l'esclave, rendu via slavecoup.png. */
    public static final Item SLAVE_COLLAR = register("slave_collar",
            Item::new, new Item.Properties().stacksTo(1)
                    .component(DataComponents.EQUIPPABLE,
                            Equippable.builder(EquipmentSlot.HEAD).setAsset(SLAVE_COLLAR_ASSET).build()));

    // P8 — détention
    /** Chaînes de prisonnier : sur un joueur K.O., l'emprisonnent (sans asservir). */
    public static final Item PRISONER_CHAINS = register("prisoner_chains",
            PrisonerChainsItem::new, new Item.Properties().stacksTo(1));

    // P6 — laisse
    /** Chaîne en fer : enchaîne/détache un de SES esclaves (suivi forcé, file indienne). */
    public static final Item IRON_CHAIN = register("iron_chain",
            IronChainLeashItem::new, new Item.Properties().stacksTo(1));

    // P9 — évasion
    /** Lime d'évasion : 20 s de limage par session, use les fers jusqu'à la liberté. */
    public static final Item ESCAPE_FILE = register("escape_file",
            EscapeFileItem::new, new Item.Properties().stacksTo(1).durability(64));

    // P14 — économie / primes
    /** Avis de recherche : généré par un prisonnier, revendable au marché. */
    public static final Item WANTED_POSTER = register("wanted_poster",
            WantedPosterItem::new, new Item.Properties().stacksTo(16));

    // rev1.1 — cage forcée à la lime
    /** Cage cassée : restes d'une cage forcée. Se répare avec 2 chaînes en fer vanilla. */
    public static final Item BROKEN_CAGE = register("broken_cage",
            Item::new, new Item.Properties().stacksTo(16));

    /** Bracelet d'enchaînement : affiché dans les 2 mains d'un captif menotté (purement visuel). */
    public static final Item MANACLES = register("manacles",
            Item::new, new Item.Properties().stacksTo(1));

    private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, SlaveMC.id(name));
        Item item = factory.apply(properties.setId(key));
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }

    /** Force le chargement de la classe (et donc l'enregistrement des champs statiques). */
    public static void init() {
    }
}
