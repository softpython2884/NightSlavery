# SlaveMC — Architecture technique (le COMMENT)

Vue d'ensemble technique + **contrat de nommage canonique** qui réconcilie les deux docs de conception détaillés. Pour le détail exhaustif (classe par classe, méthode par méthode, algorithmes), voir :
- [`design/CORE_PLAYER_DESIGN.md`](design/CORE_PLAYER_DESIGN.md) — cœur, infra, joueur.
- [`design/ENTITY_ECONOMY_DESIGN.md`](design/ENTITY_ECONOMY_DESIGN.md) — villageois, IA, économie.

> ⚠️ Les identifiants Java (classes, méthodes, champs) utilisent les **mappings Mojang** (`Item`, `Item.Properties`, `Level`, `ServerPlayer`, `LivingEntity`, `ItemStack`, `BlockEntity`, `MobEffect`, `AbstractContainerMenu`, `MenuType`, `DataComponentType`, `CustomPacketPayload`, `Villager`, `Goal`, `SavedData`…), **pas** Yarn.

---

## 0. Décisions confirmées (priment sur les docs `design/`)

En cas de divergence, **ces docs canoniques (GAME_DESIGN / ARCHITECTURE / ROADMAP) et les décisions ci-dessous l'emportent** sur les docs `design/` (rédigées en parallèle, avant ces choix) :
- **Namespace** : `fr.night.slavemc` (mod id `slavemc`, maven_group `fr.night`). *(Remplace un ancien namespace dérivé par erreur d'un projet désormais fermé.)*
- **Localisation** : **français uniquement** (`fr_fr.json`). Pas de `en_us`.
- **Auto-libération** : un captif peut se libérer avec **sa propre** clé liée → le propriétaire doit sécuriser la clé. Gamerule `slavemcSelfLiberation` (défaut ON).
- **Bouclier de garde** : **décoratif** + légère **Résistance** tant qu'il est tenu (pas de blocage actif).
- **Assets** : textures **générées par code** (voir ROADMAP § Assets) — aucune dépendance à un artiste.

---

## 1. Stack & build

### 1.1 Prérequis
- **JDK 21 obligatoire** (la machine n'a que 8 et 17). Installer Microsoft OpenJDK 21 / Temurin 21, **ou** configurer le toolchain Gradle (`java.toolchain.languageVersion = 21`) avec auto-provisioning (plugin foojay-resolver). Sans JDK 21, rien ne compile.
- **Gradle 8.14 ou 9.x** via le **wrapper** (le `gradle` système 8.12 ne convient pas).

### 1.2 Génération du scaffold (M1)
**Ne pas deviner l'id/version exacts du plugin Loom à la main.** Générer le squelette depuis le **générateur officiel** (https://fabricmc.net/develop/template/) ou cloner la branche `1.21` de `fabric-example-mod`, **puis** fixer les versions ci-dessous et adapter au package `fr.night.slavemc`. Activer les **split source sets** (`loom { splitEnvironmentSourceSets() }`).

### 1.3 `gradle.properties` (valeurs cibles)
```properties
org.gradle.jvmargs=-Xmx2G
org.gradle.parallel=true

minecraft_version=1.21.11
loader_version=0.18.1
fabric_api_version=0.140.2+1.21.11
# loom_version: prendre celui du template officiel (≈1.14) — ne pas coder en dur sans vérifier

mod_version=0.1.0
maven_group=fr.night
archive_base_name=slavemc
```

### 1.4 `build.gradle` (points clés)
- Plugin `fabric-loom` (id/version du template officiel).
- `mappings loom.officialMojangMappings()` — **PAS** Yarn.
- `sourceCompatibility`/`targetCompatibility` = `JavaVersion.VERSION_21`, `options.release = 21`, idéalement via `java.toolchain.languageVersion = JavaLanguageVersion.of(21)`.
- `dependencies` : `minecraft`, `mappings loom.officialMojangMappings()`, `modImplementation` loader + fabric-api.

### 1.5 `fabric.mod.json`
- `id: "slavemc"`, `environment: "*"`.
- Entrypoints : `main → fr.night.slavemc.SlaveMC`, `client → fr.night.slavemc.client.SlaveMCClient`. (+ `fabric-datagen` si datagen utilisée.)
- `mixins: ["slavemc.mixins.json", "slavemc.client.mixins.json"]`.
- `depends`: fabricloader, minecraft `1.21.11`, java `>=21`, fabric-api.
- **Localisation : français uniquement** — un seul fichier `assets/slavemc/lang/fr_fr.json`. Toutes les `Component` passent par des clés de traduction (jamais de texte en dur), pour rester propre même si on ajoute l'anglais plus tard.

---

## 2. Arborescence des packages

Base `fr.night.slavemc`, split sources Loom :
```
src/main/java   → commun + serveur
src/client/java → client only (screens, HUD, mixins client)
```

```
fr.night.slavemc
├─ SlaveMC                      (ModInitializer — bootstrap, ordre strict)
├─ registry/                    ModItems, ModBlocks, ModBlockEntities, ModComponents,
│                               ModEffects, ModMenus, ModSounds, ModAttachments,
│                               ModPayloads, ModGameRules, ModCommands, ModTags, ModItemGroup
├─ state/                       CaptiveState, CaptiveData, RestraintFlags, Objective,
│                               ObjectiveType, Anchor, CaptiveStateManager, codecs
├─ persistence/                 SlaveRegistryState (SavedData), CaptiveRef, OwnershipIndex
├─ ko/                          KoManager, KoState, KoServerEvents          (joueur K.O.)
├─ capture/                     CapturePipeline, CageProgress, EnslavementService
├─ restraint/                   ForcedEquipment, EquipmentGuard, ForcedFollow, ChainGroup, AnchorLeash
├─ effect/                      (effets marqueurs optionnels — sinon vanilla)
├─ item/                        SlaveKeyItem, SlaveScepterItem, SlaveChainsItem, PrisonerChainsItem,
│                               IronChainLeashItem, MatraqueItem, EscapeFileItem,
│                               CopperChestplate/LeggingsItem, FootShacklesItem, WantedPosterItem
├─ block/                       CageBlock(+Entity), MagnetiteBlock, SlaveMarketBlock(+Entity)
├─ menu/                        KoLootMenu, SlaveInventoryMenu, WorkerControlMenu, GuardControlMenu,
│                               PrisonerControlMenu, SlaveMarketMenu, MenuOpener, *MenuData
├─ entity/
│   ├─ data/                    VillagerJobData (+enums JobRole/WorkTaskType/WorkerStatus/
│   │                           GuardMode/PrisonMode), TaskConfig
│   ├─ ai/                      JobAccess, WorkScanner, MiningController, WorkNavigation,
│   │                           ContainerAccess, CropRegistry, SaplingRegistry, JobTuning
│   └─ goal/                    ChopTreeGoal, MineGoal, FarmGoal, DepositGoal, EatFromSupplyGoal,
│                               ReturnToAnchorGoal, GuardPatrolGoal, GuardDefendGoal,
│                               PrisonerPaceGoal, target/Guard*TargetGoal
├─ economy/                     OwnershipService, MarketService, EconomyTuning
├─ command/                     SlaveCommand (/slave), ChainCommand (/chaine)
├─ event/                       InteractionBlockers, ObjectiveTracker, ConnectionEvents
├─ net/payload/                 records CustomPacketPayload (S2C + C2S) ; ServerNetworking
├─ mixin/                       LivingEntityHurtMixin, SlotMayPickupMixin, VillagerMixin, …
└─ util/                        SlaveMcText, PlayerLookup, TickScheduler

src/client/java/.../client
├─ SlaveMCClient, ClientNetworking, ClientState, SelectionModeHandler
├─ screen/                      KoLootScreen, SlaveInventoryScreen, ScepterManageScreen,
│                               ScepterDashboardScreen, WorkerControlScreen, GuardControlScreen,
│                               PrisonerControlScreen, SlaveMarketScreen, widget/
├─ hud/                         KoOverlay, EscapeOverlay, (énergie/statut villageois)
└─ mixin/                       PauseScreenMixin
```

Un **seul abonnement** `ServerTickEvents.END_SERVER_TICK` (dispatcher `SlaveMcServerTick`) qui appelle dans l'ordre : `KoManager`, `CapturePipeline`, `EquipmentGuard`, `ForcedFollow`, `AnchorLeash`, `TickScheduler`.

---

## 3. Modèle de données

### 3.1 `CaptiveState` (enum)
`FREE`, `ENSLAVED`, `IMPRISONED`. Partagé joueurs + villageois.

### 3.2 `CaptiveData` (record — attachment partagé, joueur ET villageois)
Champs : `state`, `Optional<UUID> owner`, `Optional<Anchor> anchor`, `double maxDistance`, `RestraintFlags flags`, `Optional<UUID> chainGroup`, `List<Objective> objectives`, `int freedomProgress`, `int escapeProgress`, `long enslavedAtGameTime`, `Optional<ArmorBackup> armorBackup`, `int quitPenaltyTicks`.
- `RestraintFlags(weaponsAllowed, bouletOn, swordBlockOn, itemsDisabled, chainedToOwner)`.
- `Anchor(ResourceKey<Level> dimension, BlockPos center, int radius)`.
- `Objective(ObjectiveType type, ResourceLocation target, int required, int current, String labelKey)`.
- `ArmorBackup(head, chest, legs, feet)` (ItemStacks).
- **Codec** (persistance) + **StreamCodec** (sync). UUID via `UUIDUtil.CODEC`, ItemStack via `ItemStack.OPTIONAL_CODEC`, etc.

### 3.3 `VillagerJobData` (attachment — villageois uniquement)
Couche « métier » par-dessus `CaptiveData`. Champs : `JobRole role {NONE,WORKER,GUARD,PRISONER}`, `WorkTaskType {NONE,CHOP,MINE,FARM}`, `TaskConfig`, `int energy` (synced), `WorkerStatus status` (synced), `List<BlockPos> depositChests/supplyChests`, `GuardMode {STAY_IMMOBILE,RETALIATE,ATTACK_HOSTILES}` (synced), `List<BlockPos> waypoints`, `boolean patrolLoop`, `PrisonMode {POTATOES,POSTERS}`, `int prisonerProgress`, `int posterTier`, `BlockPos prisonOutputPos`. État IA transitoire (MiningController, scanner, compteurs) **non sérialisé** (champs sur les Goals / `@Unique`).
- L'**inventaire interne** de l'ouvrier (`SimpleContainer`, 27 slots) vit en champ `@Unique` sur `Villager` via mixin, persisté via `addAdditionalSaveData/readAdditionalSaveData`, exposé par l'interface duck `SlaveInventoryHolder`.

### 3.4 `SlaveRegistryState extends SavedData` (registre monde, sur l'overworld)
Index global : `captivesByOwner: Map<UUID, Set<CaptiveRef>>`, `ownerByCaptive: Map<UUID, UUID>`, `anchors: Map<GlobalPos, AnchorRecord>`, `cages: Map<GlobalPos, CageRecord>`, `chainGroups: Map<UUID, ChainGroupRecord>`, `marketRefs`. Codec-first (1.21 `SavedData.Type`). `setDirty()` après chaque mutation. Façade mémoire `OwnershipIndex`.
> **Pourquoi attachment + SavedData** : l'attachment porte l'état sur l'entité (autorité du comportement, voyage avec l'entité) ; le SavedData est l'index inter-entités pour le tableau de bord et les captifs hors-ligne/non chargés. Les deux sont écrits **au même endroit** (`CaptiveStateManager`/`EnslavementService`) pour rester cohérents.

### 3.5 Data components (items)
`SLAVE_BOND{UUID captive, boolean isPlayer, String name}` (clé/chaînes liées), `ESCAPE_DAMAGE: int` (0–100 sur les fers), `RESTRAINT_OWNER: UUID` (option), `ANCHOR_LINK: GlobalPos` (option). Enregistrés `persistent + networkSynchronized`.

### 3.6 Effets
**Réutiliser vanilla** : `MOVEMENT_SLOWDOWN` (boulet, réappliqué chaque tick), `DIG_SLOWDOWN` (fatigue cage/punition), `HUNGER` (punition). Aucun effet custom requis (1–2 marqueurs HUD optionnels, défaut off).

---

## 4. Contrat de nommage canonique (réconciliation)

Les deux docs de conception ont été écrites en parallèle ; en cas de divergence, **ces noms font foi** :

| Concept | Nom canonique | Alias dans `ENTITY_ECONOMY_DESIGN` |
|---|---|---|
| Attachment captif partagé | `ModAttachments.CAPTIVE : AttachmentType<CaptiveData>` | `SlaveAttachments.CAPTIVE` |
| Attachment job villageois | `ModAttachments.VILLAGER_JOB : AttachmentType<VillagerJobData>` | `SlaveAttachmentsExt.JOB` |
| Registre monde | `persistence.SlaveRegistryState` (+ `OwnershipIndex`) | `CaptiveRegistry` |
| API d'état/transitions | `state.CaptiveStateManager` | (consommé) |
| Transfert de propriété + réémission de clé | méthode dans `CaptiveStateManager`/`EnslavementService` ; `economy.OwnershipService.transfer(...)` **délègue** à elle | `OwnershipService.transfer` |
| Fabrique/prédicat de clé | `SlaveKeyItem.make(captiveUuid,…)` / `SlaveKeyItem.matches(stack,uuid)` | `Core.makeSlaveKey` / `keyMatches` |
| Enregistrement réseau | **un seul** `registry.ModPayloads` enregistre TOUS les payloads (cœur + entités/éco) | `ModPayloadsAi` (à fusionner dans `ModPayloads`) |
| Init | **un seul** `SlaveMC` ModInitializer appelle des `static init()` par module | `SlaveMcEntityEconomyInit`/`EconomyModule.init()` |

**Règle** : il n'y a **qu'un** ModInitializer, **qu'un** registrar de payloads, **qu'un** attachment `CAPTIVE`. Les modules « entité/éco » exposent des `static init()` appelés depuis `SlaveMC.onInitialize()`.

---

## 5. Décision d'IA des villageois (essentielle)

**Option B : mixin sur `net.minecraft.world.entity.npc.Villager` + injection de `Goal`s custom dans le `goalSelector`/`targetSelector`, gating sur l'attachment. On garde `EntityType.VILLAGER`. Pas d'entité custom, pas de remplacement d'entité.**

Justification : la capture est une **conversion sur place** (on pose juste l'attachment sur le villageois existant) → on **préserve** position, métier, échanges, **UUID** (crucial pour le registre + la clé), persistance et rendu, gratuitement. Remplacer l'entité casserait tout ça.

**Détail porteur** : en 1.21 le villageois tourne sur le **`Brain`**, pas le `goalSelector`. Le mixin **annule `customServerAiStep()`** quand le villageois est *managé* (ouvrier/garde/prisonnier) pour que le Brain ne ré-émette pas de cibles de déplacement → nos Goals (ajoutés au `goalSelector`, qui tourne via `Mob.serverAiStep`) deviennent autoritaires. Les Goals sont tous *gatés* par `JobAccess` (un villageois libre = vanilla intact). Pour les gardes à distance, le mixin **implémente `RangedAttackMob`/`CrossbowAttackMob`** sur `Villager`. La génération de valeur du prisonnier (patates/avis) est un **compteur dans le tick mixin**, pas un Goal.

Algorithme de **cassage de bloc par l'entité** (cœur de l'ouvrier, `MiningController`) : path adjacent → progression par tick = `1/destroyTicks` (selon dureté), `swing()` + `destroyBlockProgress(entityId,…)` (fissures) → à 100 % : `Block.getDrops(...)` avec un **outil virtuel** → insertion dans l'inventaire interne (pas d'items au sol) → coût d'énergie. Voir `ENTITY_ECONOMY_DESIGN` §2.0.

---

## 6. Réseau (server-authoritative)

Pattern unique : `record … implements CustomPacketPayload` + `static final Type<…> TYPE` + `StreamCodec`, enregistrés via `PayloadTypeRegistry.playS2C()/playC2S()`. Tous les handlers C2S tournent sur le thread serveur et **revalident l'autorité** (propriétaire réel lu dans `SlaveRegistryState`, état lu dans l'attachment, proximité) **avant** toute mutation. **Le serveur ne fait jamais confiance au client.**

Payloads clés (liste exhaustive dans les docs design) : 
- **Cœur** S2C `SlaveStateSync`, `KoStateSync`, `EscapeProgress`, `OpenScepterMenu`, `ScepterDashboard` ; C2S `KoRecover`, `EscapeUse`, `ChainGrab`, **`ScepterAction`** (le plus sensible — dispatch d'un enum d'actions, args clampés serveur).
- **Entités/éco** C2S `SetAnchor`, `SetWorkRadius`, `SetTask`, `SetChest`, `SetGuardMode`, `GuardWaypoint`, `SetPrisonMode`, `MarketSell`, `MarketRedeemPoster` ; S2C `JobSnapshot`, `JobStatusUpdate`, `EnterSelectionMode`, `MarketResult`.

GUI : menus **avec slots d'items** (`KoLoot`, `SlaveInventory`, `GuardControl` équipement, `SlaveMarket`) = `AbstractContainerMenu` + `AbstractContainerScreen`. Panneaux **boutons/infos** (sceptre, tableau de bord, worker/prisoner config) = **Screen client pur** ouvert par packet, actions = C2S validés.

---

## 7. Mixins

| Mixin | Cible | But |
|---|---|---|
| `LivingEntityHurtMixin` | `LivingEntity#hurt` (vérifier le nom exact 1.21.11 : `hurt`/`hurtServer`) | **K.O. au lieu de mort** : `@Inject HEAD cancellable`, plancher la vie ≥1, `KoManager.knockDown`. |
| `SlotMayPickupMixin` | `Slot#mayPickup(Player)` | **Verrou armure** : `false` si stack marquée + porteur esclave. |
| `PauseScreenMixin` (client) | `PauseScreen` init | Cacher/désactiver « Sauvegarder et quitter » si prisonnier (lookup par clé de traduction, défensif). |
| `VillagerMixin` | `Villager` | Linchpin IA : suspension Brain, install des Goals, tick prisonnier, interfaces ranged, inventaire interne. |
| (option) `AbstractContainerMenuClickedMixin`, `PlayerDropMixin` | défense en profondeur verrou armure | |

⚠️ Préférer `@Inject HEAD/TAIL cancellable` plutôt que `@Redirect/@Overwrite`. **Les 2 signatures à confirmer contre le code Mojmap 1.21.11 au moment de coder** : `LivingEntity#hurt(...)` et `Villager#customServerAiStep()`. Membres mixin préfixés `slavemc$` / `@Unique`.

---

## 8. Risques majeurs (et parade)
1. **K.O. sans mort** — intercepter `hurt` au HEAD, ne jamais laisser la vie à 0, tout derrière `koOnLethal`.
2. **Verrou armure** — empiler Binding Curse + `Slot#mayPickup` + `EquipmentGuard` (re-équipement tick).
3. **Cassage de bloc / perf scan** — `MiningController` déterministe + `WorkScanner` incrémental/caché/budgété (scan toutes les ~20-40 ticks, curseur, cap de positions).
4. **Suspension du Brain villageois** — `@Inject cancellable` uniquement si managé ; vider les mémoires à la conversion ; fallback : Brain vide.
5. **Bouton quitter** — la **punition reconnexion** est le vrai mécanisme ; le mixin client n'est qu'un déterrent.
6. **Cohérence attachment↔SavedData** — toutes les transitions passent par `CaptiveStateManager`/`EnslavementService` ; passe de réconciliation au démarrage.

Détails et fallbacks complets : §12 de `CORE_PLAYER_DESIGN` et §8 de `ENTITY_ECONOMY_DESIGN`.
