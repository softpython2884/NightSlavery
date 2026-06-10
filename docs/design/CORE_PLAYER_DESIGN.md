# SlaveMC — Technical Design Document (Player + Infrastructure scope)

Target: Minecraft 1.21.11 · Java 21 · Fabric Loader 0.18.x · Fabric API ~0.140.x · Loom 1.14 · Mojang official mappings. Mod id `slavemc`, base package `fr.night.slavemc`.

A note on the environment: the machine currently has JDK 17 and Gradle 8.12 on PATH. M1 must therefore (a) install JDK 21 (or point `org.gradle.java.home` / toolchain at a JDK 21) and (b) use the Gradle wrapper pinned to 8.14/9.x rather than the system Gradle. This is called out in M1's verification.

---

## 0. Naming and conventions used in this document

- All identifiers use Mojmap names: `Item`, `Item.Properties`, `Level`, `ServerLevel`, `Player`, `ServerPlayer`, `LivingEntity`, `ItemStack`, `BlockEntity`, `BlockState`, `Block`, `BlockBehaviour.Properties`, `MobEffect`, `MobEffectInstance`, `AbstractContainerMenu`, `AbstractContainerScreen`, `MenuType`, `SoundEvent`, `DataComponentType`, `ResourceLocation`, `RegistryFriendlyByteBuf`, `StreamCodec`, `CustomPacketPayload`.
- `id(String path)` helper everywhere = `ResourceLocation.fromNamespaceAndPath("slavemc", path)`.
- "Captive" = either an enslaved or imprisoned entity (player or villager). "Holder"/"owner" = the controlling player.
- Two states, one enum, applied to both players and villagers: `FREE`, `ENSLAVED`, `IMPRISONED`.

---

## 1. Architecture overview

### 1.1 Source sets (Fabric split-sources via Loom)

Use Loom's official split source sets so client-only code physically cannot leak server-side:

```
src/main/java   -> common + server (loaded on both sides)
src/client/java -> client-only (screens, renderers, client networking handlers, client mixins)
src/main/resources
src/client/resources
```

`build.gradle` sets `loom { splitEnvironmentSourceSets() }` and `fabricApi { configureDataGeneration() }` (optional datagen, see M2). `fabric.mod.json` declares two entrypoints (`main`, `client`) plus a `fabric-datagen` entrypoint if datagen is used, and two mixin config files (`slavemc.mixins.json`, `slavemc.client.mixins.json`).

### 1.2 Package layout under `fr.night.slavemc`

```
fr.night.slavemc
├─ SlaveMC.java                         (ModInitializer — MOD_ID, LOGGER, calls all bootstraps)
│
├─ registry/                            (central registration; no logic)
│   ├─ ModItems.java
│   ├─ ModBlocks.java
│   ├─ ModBlockEntities.java
│   ├─ ModComponents.java               (DataComponentType registry)
│   ├─ ModEffects.java                  (MobEffect registry)
│   ├─ ModMenus.java                    (MenuType registry)
│   ├─ ModSounds.java
│   ├─ ModAttachments.java              (AttachmentType registry)
│   ├─ ModPayloads.java                 (PayloadTypeRegistry + server handler binding)
│   ├─ ModGameRules.java
│   ├─ ModCommands.java                 (Brigadier command registration)
│   ├─ ModTags.java                     (item/block TagKeys)
│   └─ ModItemGroup.java                (creative tab)
│
├─ state/                               (the shared state model — the heart of the mod)
│   ├─ CaptiveState.java                (enum FREE/ENSLAVED/IMPRISONED)
│   ├─ CaptiveData.java                 (record: per-captive persistent state, side-agnostic)
│   ├─ RestraintFlags.java             (record: weapons/boulet/swordBlock/itemsDisabled bits)
│   ├─ Objective.java                   (record: type, target, progress, label)
│   ├─ ObjectiveType.java               (enum: BREAK_BLOCK, PICKUP_ITEM, KILL_ENTITY, ...)
│   ├─ Anchor.java                      (record: BlockPos + radius + dimension)
│   ├─ CaptiveStateManager.java         (static API: get/set state on player OR villager)
│   └─ codec/                           (Codec + StreamCodec for all of the above)
│       ├─ CaptiveDataCodecs.java
│       └─ ...
│
├─ attachment/
│   ├─ PlayerSlaveData.java             (mutable view wrapper around CaptiveData for players)
│   └─ EntityCaptiveData.java           (thin attachment payload for non-player LivingEntity)
│
├─ persistence/
│   ├─ SlaveRegistryState.java          (PersistentState/SavedData: owner -> captives, anchors, cages)
│   ├─ CaptiveRef.java                  (record: UUID + boolean isPlayer + last known name/dim)
│   └─ OwnershipIndex.java              (in-memory reverse index built from SlaveRegistryState)
│
├─ ko/                                  (knockdown subsystem)
│   ├─ KoManager.java                   (server tick: downed timers, self-recovery, lethal interception API)
│   ├─ KoState.java                     (record stored in attachment: downedUntil, recoverAt, attacker)
│   └─ KoServerEvents.java              (registers damage/tick hooks)
│
├─ capture/
│   ├─ CapturePipeline.java             (KO->chains->cage->45s->enslave; state machine)
│   ├─ CageProgress.java                (transient per-captive cage timer tracker)
│   └─ EnslavementService.java          (the "lock copper armor + curses + key" routine)
│
├─ restraint/
│   ├─ ForcedEquipment.java             (apply/maintain copper armor + foot shackles)
│   ├─ EquipmentGuard.java              (tick re-equip + auto-restore-if-broken)
│   ├─ ForcedFollow.java                (velocity-pull + teleport-back, conga line)
│   ├─ ChainGroup.java                  (record: ordered list of captive UUIDs = one conga line)
│   └─ AnchorLeash.java                 (server tick: teleport back toward magnetite anchor)
│
├─ effect/
│   ├─ ShackleSlownessEffect.java       (custom MobEffect OR just vanilla Slowness; see §2.5)
│   └─ ImprisonedEffect.java            (marker effect, optional — see §6)
│
├─ item/
│   ├─ SlaveKeyItem.java
│   ├─ SlaveScepterItem.java
│   ├─ SlaveChainsItem.java             (enslave-capable restraint)
│   ├─ PrisonerChainsItem.java          (restrain without enslaving)
│   ├─ IronChainLeashItem.java          (forced-follow / conga grab)
│   ├─ MatraqueItem.java                (KO baton)
│   ├─ EscapeFileItem.java             (the "lime" / file)
│   ├─ CopperChestplateItem.java        (extends ArmorItem; locked)
│   ├─ CopperLeggingsItem.java
│   └─ FootShacklesItem.java            (boots-slot "boulet")
│
├─ block/
│   ├─ CageBlock.java
│   ├─ CageBlockEntity.java
│   ├─ MagnetiteBlock.java              (anchor)
│   └─ MagnetiteBlockEntity.java        (stores radius; optional — see §2.4)
│
├─ menu/                                (server-side AbstractContainerMenu)
│   ├─ KoLootMenu.java                  (loot a downed player's inventory)
│   ├─ SlaveInventoryMenu.java          (owner searches enslaved player inventory)
│   └─ (scepter/dashboard are client Screens opened via packet — see §1.3)
│
├─ command/
│   ├─ SlaveCommand.java                (/slave ...)
│   └─ ChainCommand.java                (/chaine)
│
├─ event/
│   ├─ InteractionBlockers.java         (Use/Attack callbacks for IMPRISONED + restraint flags)
│   ├─ ObjectiveTracker.java            (block-break / pickup / kill hooks -> increment objectives)
│   ├─ ConnectionEvents.java            (join/disconnect: quit-punishment, re-sync)
│   └─ ServerLifecycleEvents.java      (start/stop: load OwnershipIndex)
│
├─ net/
│   ├─ payload/                         (CustomPacketPayload records, both directions)
│   │   ├─ OpenScepterMenuS2CPayload.java
│   │   ├─ ScepterDashboardS2CPayload.java
│   │   ├─ SlaveStateSyncS2CPayload.java
│   │   ├─ KoStateSyncS2CPayload.java
│   │   ├─ EscapeProgressS2CPayload.java
│   │   ├─ ScepterActionC2SPayload.java
│   │   ├─ KoRecoverC2SPayload.java
│   │   ├─ EscapeUseC2SPayload.java
│   │   └─ ChainGrabC2SPayload.java
│   └─ ServerNetworking.java            (registers C2S receivers; static send helpers for S2C)
│
└─ util/
    ├─ SlaveMcText.java                 (Component constants/builders, French-first)
    ├─ PlayerLookup.java                (resolve UUID -> ServerPlayer / offline name cache)
    └─ TickScheduler.java               (lightweight delayed-task queue on server thread)
```

Client source set (`src/client/java/fr/night/slavemc/client`):

```
client/
├─ SlaveMCClient.java                   (ClientModInitializer)
├─ ClientNetworking.java               (registers S2C receivers)
├─ ClientState.java                    (client-side cache of own CaptiveState/KO for HUD gating)
├─ screen/
│   ├─ KoLootScreen.java               (AbstractContainerScreen<KoLootMenu>)
│   ├─ SlaveInventoryScreen.java       (AbstractContainerScreen<SlaveInventoryMenu>)
│   ├─ ScepterManageScreen.java        (single-slave control panel; pure Screen)
│   ├─ ScepterDashboardScreen.java     (list of all captives; pure Screen)
│   └─ widget/                          (buttons, captive-row widget, toggle widget)
├─ hud/
│   ├─ KoOverlay.java                  ("VOUS ÊTES À TERRE" + recover countdown)
│   └─ EscapeOverlay.java              (file progress bar during the 20s)
├─ render/
│   ├─ CageRenderer.java               (BlockEntityRenderer — optional, bars/occupant)
│   └─ DownedPlayerLayer.java          (optional prone-pose render layer)
└─ mixin/
    └─ PauseScreenMixin.java           (hide Save-and-Quit button while imprisoned)
```

### 1.3 Bootstrap order (`SlaveMC.onInitialize`)

Strict order to satisfy registration dependencies:
1. `ModComponents.register()` (components referenced by items)
2. `ModEffects.register()`
3. `ModSounds.register()`
4. `ModBlocks.register()` → `ModBlockEntities.register()` (block entity types reference blocks)
5. `ModItems.register()` (BlockItems reference blocks; armor items reference nothing new)
6. `ModItemGroup.register()`
7. `ModMenus.register()`
8. `ModAttachments.register()`
9. `ModPayloads.register()` (type registration) → `ServerNetworking.registerReceivers()`
10. `ModGameRules.register()`
11. `ModTags` (TagKeys are just keys, no registration call needed)
12. Event wiring: `KoServerEvents.register()`, `InteractionBlockers.register()`, `ObjectiveTracker.register()`, `ConnectionEvents.register()`, server-lifecycle, `ModCommands.register()`
13. Server-tick subsystems registered via `ServerTickEvents.END_SERVER_TICK` from a single `SlaveMcServerTick` dispatcher that fans out to `KoManager.tick`, `CapturePipeline.tick`, `EquipmentGuard.tick`, `ForcedFollow.tick`, `AnchorLeash.tick`, `TickScheduler.tick` (one tick subscription, ordered, cheap).

`SlaveMCClient.onInitializeClient`: `ClientNetworking.registerReceivers()`, `ModMenus.registerScreens()` (`MenuScreens.register`), HUD callbacks (`HudRenderCallback`), key-binding for opening the dashboard from the scepter if desired, BER registration.

---

## 2. Data model

### 2.1 `CaptiveData` (shared per-captive record — players AND villagers)

This is the single source of truth attached to each captive entity. Stored via Data Attachment API. Same record type for both; only `attachment registration` differs (player vs entity), and a few fields are player-only (null/ignored for villagers).

```java
public record CaptiveData(
    CaptiveState state,            // FREE / ENSLAVED / IMPRISONED
    Optional<UUID> owner,          // controlling player UUID
    Optional<Anchor> anchor,       // magnetite center + radius + dimension key
    double maxDistance,            // leash-back distance (defaults to gamerule)
    RestraintFlags flags,          // weapons/boulet/swordBlock/itemsDisabled
    Optional<UUID> chainGroup,     // id of the ChainGroup (conga line) this captive belongs to
    List<Objective> objectives,    // assigned tasks (players only in practice)
    int freedomProgress,           // 0..freedomGoal; completing objectives advances it
    int escapeProgress,            // 0..100 shackle damage toward break
    long enslavedAtGameTime,       // for stats/UI
    Optional<ArmorBackup> armorBackup  // original 4 armor stacks captured at enslave (player only)
) { /* withX copy helpers for each field */ }
```

Supporting records:

```java
public record RestraintFlags(boolean weaponsAllowed, boolean bouletOn,
                             boolean swordBlockOn, boolean itemsDisabled,
                             boolean chainedToOwner) {}

public record Anchor(ResourceKey<Level> dimension, BlockPos center, int radius) {}

public record Objective(ObjectiveType type, ResourceLocation target, // block/item/entity id
                        int required, int current, String labelKey) {
    public boolean complete() { return current >= required; }
}

public enum ObjectiveType { BREAK_BLOCK, PLACE_BLOCK, PICKUP_ITEM, KILL_ENTITY, MINE_ANY }

public record ArmorBackup(ItemStack head, ItemStack chest, ItemStack legs, ItemStack feet) {}
```

Defaults: `CaptiveData.FREE_DEFAULT` = `FREE`, empty owner/anchor, `maxDistance = gamerule defaultMaxDistance`, all flags false except `weaponsAllowed=false`, empty objectives, 0/0 progress, empty armor backup.

**Serialization.** Provide a `Codec<CaptiveData>` (for attachment persistence + SavedData) and a `StreamCodec<RegistryFriendlyByteBuf, CaptiveData>` (for the sync packet, though sync usually sends a slimmed projection — see §5). Notes:
- `CaptiveState`, `ObjectiveType` → `Codec.STRING.xmap(Enum::valueOf, Enum::name)` or `StringRepresentable`.
- `UUID` → `UUIDUtil.CODEC` / `UUIDUtil.STREAM_CODEC`.
- `BlockPos` → `BlockPos.CODEC`; `ResourceKey<Level>` → `ResourceKey.codec(Registries.DIMENSION)`.
- `ItemStack` in `ArmorBackup` → `ItemStack.OPTIONAL_CODEC` (handles empty) and `ItemStack.OPTIONAL_STREAM_CODEC`. **Important:** attachment persistence runs through the registry-aware codec; register the attachment with `.persistent(codec)` and Fabric handles the `HolderLookup.Provider` via the level's registry access.
- `List<Objective>` → `Codec.list(Objective.CODEC)`.

### 2.2 Player attachment vs entity attachment

Two `AttachmentType`s, both carrying `CaptiveData`:
- `ModAttachments.CAPTIVE` — registered generically; the same type can be attached to any `AttachmentTarget`. Fabric allows one `AttachmentType<CaptiveData>` used on both `ServerPlayer` and `LivingEntity`. **Recommendation:** use ONE `AttachmentType<CaptiveData>` for both players and villagers to keep the shared state model literally shared. Register it `.persistent(CaptiveData.CODEC).copyOnDeath()` so it survives the (rare) respawn and KO transitions cleanly. (KO is not death, so copyOnDeath is mostly a safety net; see §3.)
- `ModAttachments.KO` — `AttachmentType<KoState>`, **non-persistent** (KO should not survive relog; relog while downed = treat as recovered, optionally with quit-punishment if also imprisoned). Player-only in practice.

Wrapper classes `PlayerSlaveData` / `EntityCaptiveData` are thin static helpers: `get(entity)`, `set(entity, data)`, plus mutate-and-sync convenience (`update(player, fn)` that applies a `UnaryOperator<CaptiveData>`, writes the attachment, marks dirty, and pushes a sync packet to relevant clients).

### 2.3 `SlaveRegistryState` (world/server PersistentState / SavedData)

One `SavedData` stored on the **overworld** `ServerLevel` (`getServer().overworld().getDataStorage()`), id `"slavemc_registry"`. It is the authoritative cross-cutting index that the dashboard and the villager/market architect both query.

```java
public class SlaveRegistryState extends SavedData {
    // owner UUID -> set of captives (players + villagers)
    private final Map<UUID, Set<CaptiveRef>> captivesByOwner;
    // captive UUID -> owner UUID (reverse, for O(1) "who owns me")
    private final Map<UUID, UUID> ownerByCaptive;
    // anchor blocks placed in world: BlockPos(+dim) -> ownerUUID + radius
    private final Map<GlobalPos, AnchorRecord> anchors;
    // cage blocks: GlobalPos -> CageRecord (occupant UUID, captureStartTick)
    private final Map<GlobalPos, CageRecord> cages;
    // chain groups (conga lines): groupId -> ordered List<UUID> + ownerUUID
    private final Map<UUID, ChainGroupRecord> chainGroups;
    // references for market/bounty consumed by the other architect (opaque blobs keyed by UUID)
    private final Map<UUID, CompoundTag> marketRefs;   // see §10 shared API
}
```

Records: `CaptiveRef(UUID id, boolean isPlayer, String lastName, ResourceKey<Level> lastDim)`, `AnchorRecord(UUID owner, int radius)`, `CageRecord(UUID occupant, long startTick)`, `ChainGroupRecord(UUID owner, List<UUID> order)`.

**Serialization:** `SavedData` in 1.21 uses the `Codec`-based `SavedData.Type<>` registration (factory + codec + `DataFixTypes`). Build one big record-style `Codec<SlaveRegistryState>` from the maps (`Codec.unboundedMap(...)`), or implement the `CompoundTag save(...)` / static `load(...)` pair — recommend the Codec route since 1.21.11 SavedData is codec-first. Call `setDirty()` after every mutation. Provide a static `get(ServerLevel)` accessor that computes/loads it.

`OwnershipIndex` is the in-memory convenience facade over this (avoids passing `ServerLevel` everywhere); rebuilt on server start from the loaded `SlaveRegistryState`, write-through on changes. The dashboard query "all captives of player X" = `captivesByOwner.get(x)` joined with live `CaptiveData` (resolve each `CaptiveRef` to its entity if loaded, else show cached name + last dim + "offline/unloaded").

**Why both attachment AND SavedData:** the attachment lives on the entity (authoritative for the captive's own behavior, travels with the entity, auto-persists per-entity). The SavedData is the global cross-entity index needed for the dashboard and for finding captives whose entities aren't currently loaded (offline players, unloaded villagers). They are kept consistent through `EnslavementService` / freeing code paths (single chokepoints that write both).

### 2.4 Item data components (`ModComponents`)

```java
// Slave Key & prisoner chains bound to a captive
SLAVE_BOND : DataComponentType<SlaveBond>
    record SlaveBond(UUID captive, boolean isPlayer, String captiveName)
    Codec from RecordCodecBuilder; StreamCodec for client tooltip.

// Foot shackles / copper armor durability-toward-escape (mirror of escapeProgress for tooltip)
ESCAPE_DAMAGE : DataComponentType<Integer>   // 0..100 shown on shackles
    Codec.INT / ByteBufCodecs.VAR_INT

// Generic "this restraint item is configured/owned" marker for chains/leash
RESTRAINT_OWNER : DataComponentType<UUID>     // who crafted/owns the chain (optional)

// Anchor item link (a magnetite item that remembers a placed anchor pos) — optional
ANCHOR_LINK : DataComponentType<GlobalPos>
```

Register via `Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id("slave_bond"), DataComponentType.<SlaveBond>builder().persistent(CODEC).networkSynchronized(STREAM_CODEC).build())`.

### 2.5 Status effects (`ModEffects`)

- `SHACKLE_SLOWNESS`: **Recommendation — do NOT make a custom effect; reuse vanilla `MobEffects.MOVEMENT_SLOWDOWN`** applied as an infinite, ambient, hidden-particles instance, re-applied each tick by `EquipmentGuard` while foot shackles are worn and `bouletOn`. Rationale: a custom effect adds an attribute-modifier registration and a texture for no behavioral gain; vanilla Slowness already reduces speed and is trivially re-applied. Keep a single custom marker effect only if you want a distinct HUD icon — `ShackleSlownessEffect` is listed as optional and gated behind a config; default off.
- `IMPRISONED` marker effect: **not needed** — imprisonment is enforced by event cancellation keyed on `CaptiveState.IMPRISONED`, not by an effect. Listed as optional only for a HUD icon; default off.
- Quit-punishment effects are plain vanilla `MobEffects.HUNGER`, `MobEffects.DIG_SLOWDOWN` (Mining Fatigue), `MobEffects.MOVEMENT_SLOWDOWN` applied for N ticks on reconnect — no custom registration.

Net: `ModEffects` registers at most 0–2 optional marker effects; the milestone plan treats it as a stub registry that compiles with zero entries initially.

---

## 3. KO / knockdown subsystem (detailed)

**Trigger (recommended hybrid):**
- Primary: the **Matraque** (`MatraqueItem`). On `AttackEntityCallback` against a `Player`, if the held item is the matraque, cancel vanilla damage entirely and instead drive the KO state machine (add "stun" and lower a non-lethal stamina). This gives intentional, controllable captures.
- Secondary (gamerule-gated, `koOnLethal`, default true): a death-interception mixin so that ANY blow that *would* kill a player instead downs them. This is what prevents accidental death during a capture brawl.

**Death interception mixin (`LivingEntityHurtMixin` or `PlayerDamageMixin`):** inject at `Player#hurt` / `LivingEntity#hurt` tail or `@Inject` into the lethal branch. Cleanest target: mixin into the method that applies the final damage and checks `getHealth() <= 0` (in 1.21 the lethal path runs through `LivingEntity#hurt` → `setHealth` → `die`). Strategy: `@Inject(method = "hurt", at = @At("HEAD"), cancellable = true)` — if target is a `ServerPlayer`, `koOnLethal` is on, the player is not already KO'd, and `incomingDamage >= currentHealth`, then: cancel the hurt, set health to e.g. 1.0 (or a configured floor), record attacker, and call `KoManager.knockDown(player, attacker)`. Knockback/sound still play via manual calls. Keep the floor > 0 so vanilla never calls `die()`.

**`KoState`** (attachment, non-persistent): `record KoState(long downedSinceTick, long recoverAtTick, Optional<UUID> attacker, boolean lootable)`.

**Downed behavior while KO'd (server-driven in `KoManager.tick`):**
- Immobilize: each tick set `player.setDeltaMovement(0,...)`, apply `MobEffects.MOVEMENT_SLOWDOWN` (amplifier high) + `JUMP` (negative) + `BLINDNESS`/`DARKNESS` light + `WEAKNESS`, and set `player.setForcedPose(Pose.SWIMMING)` (prone-ish) so they visually lie down. Disable attacking/interaction by routing through the same `InteractionBlockers` check (KO counts as "cannot act").
- Self-recovery: after `recoverAtTick` (default `downedSinceTick + selfRecoverTicks`, e.g. 8s), the player may press a key → `KoRecoverC2SPayload` → server validates time elapsed → clears KO. Auto-recover at a hard cap (e.g. 15s) even without input.
- While downed, other players can loot: another player right-clicking the downed player (`UseEntityCallback`) opens `KoLootMenu` **if** `allowKoLooting` gamerule is true. The menu is a server `AbstractContainerMenu` exposing the downed player's `Inventory` as slots (read/write), so looters can take items. Closing or recovery invalidates the menu (force-close for all viewers).
- Capture handoff: while downed, using **slave chains** on the player (`UseEntityCallback`) starts the capture pipeline (§4) instead of looting.

**Client side:** `KoStateSyncS2CPayload` drives `KoOverlay` ("VOUS ÊTES À TERRE — récupération dans Xs", greyed screen, vignette) and disables the client pause/inventory if desired. Recovery key sends `KoRecoverC2SPayload`.

**Verification target:** hit a player with the matraque → they drop prone, can't move ~8s, screen shows countdown, then recover; with `allowKoLooting true`, a second player right-clicks them and opens their inventory.

---

## 4. Capture pipeline (detailed)

State machine in `CapturePipeline`, progress tracked in transient `CageProgress` (keyed by captive UUID) plus the `CageBlockEntity`:

1. **Downed** (from §3).
2. **Chained:** owner uses `SlaveChainsItem` on the downed player → sets `CaptiveData.flags.itemsDisabled = true`, applies Slowness, marks "pending capture", binds nothing yet (no owner committed until enslavement completes — or commit owner now and roll back on failure; **recommend commit-on-complete** to avoid orphan ownership). Visual: spawn chain particles, play chain sound.
3. **Caged:** the chained player must be inside a `CageBlock`'s interior (occupancy check = player AABB intersects the block's space, or standing on/within 1 block of the cage). `CageBlockEntity` records `occupant` + `captureStartTick`. While inside: apply `MobEffects.DIG_SLOWDOWN` (Mining Fatigue) for 2 min (re-applied) and tick a 45s (900-tick) timer. If the player leaves the cage interior, **reset** the 45s timer (and clear if they break free). `allowKoLooting`-style escape window is fine here.
4. **Enslave on completion (`EnslavementService.enslave(owner, captive)`):**
   - Set `CaptiveData.state = ENSLAVED`, `owner = ownerUUID`, default `flags` (weapons off, boulet on, swordBlock per config), `maxDistance = gamerule default`, anchor empty (owner sets later via scepter).
   - **Armor handoff:** capture current armor 4 stacks → store in `ArmorBackup` AND drop the originals into the player's main inventory (overflow drops to ground). Clear armor slots.
   - **Force-equip:** chest = locked Copper Chestplate, legs = locked Copper Leggings, feet = Foot Shackles ("boulet"). No helmet. Each forced stack gets: `Enchantments.BINDING_CURSE` (level 1), `DataComponents.UNBREAKABLE` (`new Unbreakable(false)`), a custom marker component so `EquipmentGuard` recognizes it, and `ESCAPE_DAMAGE = 0` on the shackles.
   - Register in `SlaveRegistryState` (owner→captive, captive→owner) and create/append a `ChainGroup` if chained-to-owner.
   - Apply permanent Slowness (via shackles), set `itemsDisabled` per chained status (enslaved-but-not-actively-chained still has copper armor locked but can use tools for work; chained = items disabled).
   - SFX: anvil land sound (`SoundEvents.ANVIL_LAND`) at the player.
   - **Owner reward:** give the owner a `SlaveKeyItem` with `SLAVE_BOND{captive, isPlayer=true, name}`.
   - Sync to both clients (`SlaveStateSyncS2CPayload`).

**Cage block** doubles as holding: an already-enslaved player can be re-caged; imprisoned players can be stored in cages too (the villager architect reuses this).

**Verification target:** matraque a player → use chains on them → push them into a cage → wait 45s → anvil sound, copper armor + shackles appear and can't be removed, Slowness applied, you receive a bound Slave Key.

---

## 5. Networking packets (`net/payload`)

All `record … implements CustomPacketPayload`, each with a `public static final CustomPacketPayload.Type<…> TYPE = new Type<>(id("…"))` and a `StreamCodec`. Registered in `ModPayloads` via `PayloadTypeRegistry.playS2C().register(...)` / `playC2S().register(...)`.

S2C (server → client):

| Payload | Fields | Purpose |
|---|---|---|
| `SlaveStateSyncS2CPayload` | `CaptiveState state, boolean hasOwner, RestraintFlags flags, int escapeProgress, int freedomProgress` | Sync the *receiving player's own* state for HUD/gating. Sent on join, on any change. |
| `KoStateSyncS2CPayload` | `boolean downed, long recoverAtTick, boolean lootable` | Drive KO overlay + recover key gating. |
| `EscapeProgressS2CPayload` | `int progress0to100, boolean active, long endTick` | Drive escape-file progress bar. |
| `OpenScepterMenuS2CPayload` | `CaptiveSnapshot target` | Open single-slave management Screen with current values. |
| `ScepterDashboardS2CPayload` | `List<CaptiveSnapshot> captives` | Open/refresh dashboard with all of owner's captives. |

`CaptiveSnapshot` = slimmed record for UI: `UUID id, boolean isPlayer, String name, CaptiveState state, RestraintFlags flags, double maxDistance, Optional<Anchor> anchor, List<Objective> objectives, int freedomProgress, boolean online`. One `StreamCodec` reused by both scepter payloads.

C2S (client → server) — every one re-validates authority server-side:

| Payload | Fields | Server validation rule |
|---|---|---|
| `KoRecoverC2SPayload` | (empty) | Sender must be KO'd and `now >= recoverAtTick`; else ignore. |
| `EscapeUseC2SPayload` | (empty, or `int slot`) | Sender must be ENSLAVED, wearing foot shackles, holding the file; rate-limit (one 20s session at a time); night-check applied server-side. |
| `ChainGrabC2SPayload` | (empty) | Sender must hold iron chain/leash; grabs front captive of nearest valid `ChainGroup` they own. |
| `ScepterActionC2SPayload` | `UUID target, ScepterAction action, CompoundTag args` | Sender must hold scepter AND be the `owner` of `target` in `SlaveRegistryState`; action enum dispatched server-side. **This is the single most security-sensitive packet.** |

`ScepterAction` enum: `SET_ANCHOR_HERE, CLEAR_ANCHOR, SET_MAX_DISTANCE, TOGGLE_BOULET, TOGGLE_WEAPONS, TOGGLE_SWORD_BLOCK, CHAIN_TO_SELF, UNCHAIN, FREE, ADD_OBJECTIVE, REMOVE_OBJECTIVE, OPEN_INVENTORY, IMPRISON, ENSLAVE_FROM_IMPRISON, TELEPORT_TO_ME(optional)`. Args carried in a small `CompoundTag` (e.g. distance value, objective spec) — validated/clamped server-side (e.g. maxDistance clamped to `[4, gamerule cap]`).

`ServerNetworking.registerReceivers()` binds each C2S to a handler that runs on the server thread (`context.player().server.execute(...)` if needed) and performs the validation above before mutating `CaptiveData` + `SlaveRegistryState` and re-syncing.

**Golden rule enforced everywhere:** the server never trusts a client-sent target/owner relationship; it always re-reads ownership from `SlaveRegistryState` and re-reads state from the captive's attachment.

---

## 6. Imprisoned behavior + quit handling

**Imprisonment** is a state set by the scepter (`IMPRISON` action, typically from a prisoner-chained or caged captive) or directly via prisoner chains (`PrisonerChainsItem` restrains → IMPRISONED, no enslave, no copper armor).

**Enforcement (`InteractionBlockers`, server-side, all cancellable Fabric events):** for any entity whose `CaptiveState == IMPRISONED` (and equivalently for KO'd, and partially for ENSLAVED+itemsDisabled):
- `UseItemCallback` → `InteractionResult.FAIL` (block all item use).
- `UseBlockCallback` → `FAIL` (no opening chests/doors/etc.).
- `UseEntityCallback` → `FAIL` (no interacting with entities) — except allow owner-initiated interactions targeting them.
- `AttackEntityCallback` → `FAIL`.
- `AttackBlockCallback` + `PlayerBlockBreakEvents.BEFORE` → return false / cancel (no mining).
- Optionally drop/deny movement isn't event-based; rely on anchor leash + Slowness if you want them pinned.

For **ENSLAVED**: only block when `flags.itemsDisabled` (i.e., actively chained). A working slave with `itemsDisabled=false` can mine/build (so objectives like "chop 400 wood" are possible) but `weaponsAllowed=false` blocks attacking with weapons and blocks equipping a sword (see equipment mixin). Copper armor stays locked regardless.

**Quit handling — two layers:**

1. **Client mixin `PauseScreenMixin`** (client source set): inject into `PauseScreen#createPauseMenu`/`init` (the screen that builds the "Save and Quit to Title"/"Disconnect" button). When `ClientState.imprisoned == true`, either remove that button from the widget list or set it disabled + relabel ("Vous êtes emprisonné"). Document brittleness: button construction order can change between MC versions; guard with a try/safe lookup by the button's translation key (`"menu.returnToMenu"` / `"menu.disconnect"`) rather than index. This is a deterrent, not airtight (alt+F4, task-kill bypass it).

2. **Server-side fallback `ConnectionEvents` (authoritative):** on disconnect, if the player was IMPRISONED (or ENSLAVED with `quitPunishment` gamerule on), set a persistent flag in `CaptiveData` (e.g. add a `quitPenaltyTicks` — extend the record OR store in a small companion attachment `PendingPenalty`). On next join (`ServerPlayConnectionEvents.JOIN`), if a penalty is pending: apply `MobEffects.HUNGER`, `MobEffects.DIG_SLOWDOWN`, `MobEffects.MOVEMENT_SLOWDOWN` for a configured duration (e.g. 60–120s), scaled by how "early" they quit if you want, then clear the pending flag. Also immediately re-assert state (re-equip forced armor, re-pin via anchor) on join.

**Recommendation:** treat the server fallback as the real mechanism and the client mixin as a nicety. Add `quitPenaltyTicks` as a field on `CaptiveData` (persistent) to avoid a second attachment.

---

## 7. Restraint, forced-follow, anchor leash, escape

### 7.1 Forced equipment + lock (`ForcedEquipment` + `EquipmentGuard` + mixin)

- `ForcedEquipment.apply(player)` builds the three locked stacks (chest/legs/feet) with Binding Curse + Unbreakable + marker component and sets them into the armor slots.
- `EquipmentGuard.tick(player)` (every server tick or every N ticks): if ENSLAVED, verify chest/legs/feet still hold the marker stacks; if missing or replaced, restore from canonical builder ("auto-restore if broken"). Re-apply infinite Slowness if `bouletOn` and shackles present. Because items are Unbreakable, "broken" really means "somehow removed"; the guard covers death-drop edge cases and creative tampering.
- **Slot-lock mixin `InventoryMenuSlotMixin` / `SlotMixin`:** prevent the player from removing the cursed armor via inventory clicks. Binding Curse already prevents *unequipping into a normal slot in survival*, but to be robust, mixin into `AbstractContainerMenu#clicked` (or `Slot#mayPickup`) so that slots holding a marker stack return `mayPickup = false` for the wearer. Target: `Slot#mayPickup(Player)` via `@Inject` cancellable returning false when the stack has the marker component and the player is the enslaved wearer. This is the strongest lock and also blocks the helmet-less exploit of swapping.
- **Sword-block (`swordBlockOn`):** mixin or event so the enslaved player can't equip/use a sword/weapon. Implement via `AttackEntityCallback` FAIL when `!weaponsAllowed` (covers "can't attack") plus a `tick` check that moves any weapon out of hand if `swordBlockOn` (or an inventory-slot guard preventing weapons in the hotbar). Recommend the event-based attack block as primary (robust, server-authoritative) and treat physical un-equip as optional polish.

### 7.2 Forced-follow + conga line (`ForcedFollow`, `ChainGroup`)

Players aren't leashable, so:
- `ChainGroup` = ordered `List<UUID>` with an `owner`. The owner holds the iron chain/leash; `ChainGrabC2SPayload` (or `/chaine`) grabs the front captive into the owner's group.
- `ForcedFollow.tick`: for each member, compute the "target" = previous member in the line (front member targets the owner). If distance to target > followStart (e.g. > 4 blocks), apply a velocity vector toward the target (`addDeltaMovement(normalized * pullStrength)`), clamped. If distance > `maxDistance` (the captive's `maxDistance`), **teleport** the captive to just behind its target (`teleportTo`), to prevent runaways/lag-abuse. Keep members spaced (don't pull if within follow radius). This yields the "file indienne" naturally: each captive chases the one ahead.
- Owner releases / re-orders via scepter or by switching off the chain item.

### 7.3 Anchor leash to magnetite (`AnchorLeash`, `MagnetiteBlock`)

- `MagnetiteBlock` placed in world records an `AnchorRecord` (owner + radius, default 300) in `SlaveRegistryState` keyed by `GlobalPos`. The scepter's `SET_ANCHOR_HERE` sets a captive's `CaptiveData.anchor` to the magnetite the owner is looking at / standing on (or the action stores the owner's current pos as a virtual anchor).
- `AnchorLeash.tick`: for each ENSLAVED captive with an anchor, if `distance(captive, anchor.center) > anchor.radius` (or the captive's `maxDistance` if smaller), teleport the captive back to within the radius (toward center, just inside the boundary), with a small message/SFX. This is the Kenshi "can't wander off the work zone" leash. Reused by the villager architect as the work-zone center.

### 7.4 Escape tool (`EscapeFileItem`, `EscapeProgress…`)

- `EscapeFileItem.use`: server-validated via `EscapeUseC2SPayload` (or `Item#use` returning a `UseAnim` + `getUseDuration` of 20s and finishing in `finishUsingItem`). **Recommend the item-use-duration approach** (vanilla "using" with a 20s `getUseDuration`, custom `UseAnim`), which gives a built-in hold animation; on `finishUsingItem`, increment `escapeProgress` and the shackles' `ESCAPE_DAMAGE` component by a per-session amount (e.g. +X, randomized), more at night (`!level.isDay()` → multiplier from gamerule `escapeNightMultiplier`). When `escapeProgress >= 100`: shackles "break" → remove foot shackles, optionally remove copper armor too (design choice: shackles break = freedom of movement; full free requires more). On full escape: set state FREE, clear owner in `CaptiveData` + `SlaveRegistryState`, remove curses/armor, SFX (item break), notify owner ("Votre esclave s'est échappé !").
- Client: `EscapeProgressS2CPayload` drives `EscapeOverlay` progress bar; the 20s session shows a filling bar; interrupting (moving too far / taking damage / unequip) cancels the session.
- Tooltip on shackles shows `ESCAPE_DAMAGE`/100 so the slave can gauge progress.

---

## 8. Items, blocks, GUI, commands — registries checklist

### 8.1 Items (`ModItems`)

| Item | Class | Notes |
|---|---|---|
| `slave_key` | `SlaveKeyItem` | Holds `SLAVE_BOND`. Use on bound captive → free; use by captive on self (if design allows self-liberation) → free. Stack size 1. |
| `slave_scepter` | `SlaveScepterItem` | Right-click NPC/slave → single mgmt menu; shift-right-click air → dashboard; targets multi-select group. Stack 1. |
| `slave_chains` | `SlaveChainsItem` | Use on KO'd/free player → start capture/enslave; gives Slowness while applied. |
| `prisoner_chains` | `PrisonerChainsItem` | Use on player → IMPRISONED, no enslave. |
| `iron_chain` (leash) | `IronChainLeashItem` | Forced-follow / conga grab. |
| `matraque` | `MatraqueItem` | KO baton (§3). |
| `escape_file` | `EscapeFileItem` | The "lime". 20s use, damages shackles. |
| `copper_chestplate_locked` | `CopperChestplateItem` | Forced armor; cursed+unbreakable when equipped. (Or reuse vanilla armor model with custom material.) |
| `copper_leggings_locked` | `CopperLeggingsItem` | " |
| `foot_shackles` | `FootShacklesItem` | Boots slot = "boulet"; permanent Slowness; holds `ESCAPE_DAMAGE`. |
| (BlockItems) | — | `cage`, `magnetite` BlockItems registered alongside blocks. |

Armor: define a `SlaveArmorMaterial` (Mojmap 1.21 uses `ArmorMaterial` as a registered data-driven holder + `Holder<ArmorMaterial>`; or simpler, reuse `ArmorMaterials.COPPER` if present in 1.21.11, else define one). Recommend defining `ModArmorMaterials.SHACKLE` with copper-like protection and a custom equip sound; register in datagen/equipment.

### 8.2 Blocks (`ModBlocks`) + BlockEntities (`ModBlockEntities`)

| Block | Class | BE |
|---|---|---|
| `cage` | `CageBlock` (directional, has interior; `BaseEntityBlock`) | `CageBlockEntity` (occupant UUID, captureStartTick, render data) |
| `magnetite` | `MagnetiteBlock` (`BaseEntityBlock` if storing radius, else plain `Block`) | `MagnetiteBlockEntity` (radius) — optional; could store radius only in SavedData |

`ModBlockEntities`: `CAGE` (`BlockEntityType.Builder.of(CageBlockEntity::new, ModBlocks.CAGE)`), optionally `MAGNETITE`.

### 8.3 Menus (`ModMenus`) + Screens

| MenuType | Server menu | Client screen | Style |
|---|---|---|---|
| `KO_LOOT` | `KoLootMenu` | `KoLootScreen` | Container (AbstractContainerMenu) — exposes downed player inventory slots. |
| `SLAVE_INVENTORY` | `SlaveInventoryMenu` | `SlaveInventoryScreen` | Container — owner searches enslaved player inventory. |
| Scepter manage | — (no MenuType) | `ScepterManageScreen` | **Pure client Screen** opened via `OpenScepterMenuS2CPayload`; buttons send `ScepterActionC2SPayload`. |
| Scepter dashboard | — | `ScepterDashboardScreen` | **Pure client Screen** via `ScepterDashboardS2CPayload`; scrollable captive list. |

**Recommendation rationale:** the two inventory-search GUIs MUST be container menus (they move ItemStacks, need slot sync + click handling). The scepter panels are button/info panels with no item movement → use a pure client `Screen` opened by packet, with all actions as validated C2S packets. This avoids fighting the container framework for non-item UI.

Register screens client-side via `MenuScreens.register(ModMenus.KO_LOOT, KoLootScreen::new)` etc.

### 8.4 SoundEvents (`ModSounds`)

Mostly reuse vanilla (`ANVIL_LAND`, `CHAIN_PLACE`, `ITEM_BREAK`). Register custom only if you want: `slave_enslaved` (anvil-ish), `chain_pull`, `escape_break`. Minimum viable = 0 custom sounds (use vanilla), `ModSounds` is a stub that compiles.

### 8.5 GameRules (`ModGameRules`)

`BoolValue` / `IntegerValue` via `GameRuleRegistry.register(...)` (Fabric):
- `slavemcEnablePlayerSlavery` (bool, default true)
- `slavemcAllowKoLooting` (bool, default true)
- `slavemcKoOnLethal` (bool, default true)
- `slavemcDefaultMaxDistance` (int, default 300)
- `slavemcAnchorRadiusDefault` (int, default 300)
- `slavemcQuitPunishment` (bool, default true)
- `slavemcQuitPenaltySeconds` (int, default 90)
- `slavemcEscapeNightMultiplier` (int, default 2) — integer x10 or plain int; use int and divide
- `slavemcEscapePerUse` (int, default 8) — progress per 20s session (day)
- `slavemcCageCaptureSeconds` (int, default 45)
- `slavemcKoSelfRecoverSeconds` (int, default 8)

### 8.6 Commands (`ModCommands` → `SlaveCommand`, `ChainCommand`)

Brigadier, registered via `CommandRegistrationCallback`. Permission: most require `permissionLevel(2)` (ops) or "is owner of target".
- `/slave free <player|uuid>` — free a captive.
- `/slave enslave <player>` — admin instant enslave.
- `/slave imprison <player>` / `/slave release <player>`
- `/slave anchor set <player>` / `/slave anchor radius <player> <n>`
- `/slave maxdist <player> <n>`
- `/slave flag <player> <weapons|boulet|swordblock> <on|off>`
- `/slave objective add <player> <type> <target> <count>` / `... remove <index>`
- `/slave dashboard` — opens own dashboard (sends `ScepterDashboardS2CPayload`).
- `/slave info <player>` — chat dump of CaptiveData (debug).
- `/chaine` — grab the front captive of your conga line (alias of `ChainGrabC2SPayload` logic, server-side).
- `/slave debug …` (give-self-key-for-uuid, force-ko self) — dev helpers, op only.

---

## 9. Mixins (`slavemc.mixins.json` + `slavemc.client.mixins.json`)

Common (server) mixins:

| Mixin | Target | Injection | Purpose |
|---|---|---|---|
| `LivingEntityHurtMixin` (or `PlayerHurtMixin`) | `net.minecraft.world.entity.LivingEntity#hurt` (the damage entry the server uses) | `@Inject HEAD cancellable` | KO-instead-of-death: if `ServerPlayer`, `koOnLethal`, damage ≥ health → cancel, floor health, call `KoManager.knockDown`. |
| `SlotMayPickupMixin` | `net.minecraft.world.inventory.Slot#mayPickup(Player)` | `@Inject TAIL/RETURN cancellable` | Lock cursed armor: if stack has the slave-armor marker and player is the enslaved wearer → return false. |
| `AbstractContainerMenuClickedMixin` (optional backup) | `AbstractContainerMenu#clicked` | `@Inject HEAD cancellable` | Defense-in-depth against shift-click moving cursed armor. |
| `PlayerDropMixin` (optional) | `Player#drop` / inventory drop on death | `@Inject` | Prevent dropping/keeping cursed armor incorrectly on KO/death edge cases. |

Client mixin:

| Mixin | Target | Injection | Purpose |
|---|---|---|---|
| `PauseScreenMixin` | `net.minecraft.client.gui.screens.PauseScreen` (init/createPauseMenu) | `@Inject TAIL` | Remove/disable the "Save and Quit"/"Disconnect" button when `ClientState.imprisoned`. Look up button by translation key, guard defensively. |

Mixin notes for the coding agent: keep injection points conservative (`HEAD`/`TAIL` with cancellable rather than fragile `@Redirect`/`@ModifyVariable` where possible); the `Slot#mayPickup` and `LivingEntity#hurt` signatures are the two to verify against 1.21.11 Mojmap at implementation time (method may be `hurtServer`/`hurt` depending on the exact 1.21.11 refactor — verify the exact name when M5/M3 lands).

---

## 10. Shared API exposed to the villager/guard/market architect

These are the contracts the other architect consumes — keep them stable:

- `CaptiveStateManager` static API: `getState(LivingEntity)`, `setState(LivingEntity, CaptiveState)`, `getData(LivingEntity)`, `update(LivingEntity, UnaryOperator<CaptiveData>)`, `enslave(LivingEntity captive, UUID owner)`, `imprison(LivingEntity)`, `free(LivingEntity)`. Works uniformly for villagers (no armor/key steps) and players.
- The single `AttachmentType<CaptiveData> ModAttachments.CAPTIVE` is shared — villagers carry the same state record.
- `SlaveRegistryState` / `OwnershipIndex`: `getCaptivesOf(UUID owner) : Set<CaptiveRef>`, `getOwnerOf(UUID captive)`, `registerCaptive(owner, CaptiveRef)`, `unregister(captive)`, `setAnchor(GlobalPos, owner, radius)`, `marketRefs` map for market/bounty blobs.
- `Anchor` / `AnchorLeash`: work-zone center reuse — villager AI can read `CaptiveData.anchor` for "stay in work zone."
- `ObjectiveTracker` hooks are generic (entity-agnostic) so guard/market objectives can reuse `Objective`.
- `ModPayloads`/`CaptiveSnapshot`: dashboard can include villager captives (snapshot already supports `isPlayer=false`).
- Events `InteractionBlockers` already neutralize IMPRISONED villagers (no separate logic needed).

Document these in a short `package-info.java` on `state/` and `persistence/` for the other architect.

---

## 11. Milestone build order

Each milestone ends compilable and launch-verifiable. The agent runs `./gradlew build` and `./gradlew runClient` (or `runServer`) at each step.

**M0 — Toolchain prep (no code).**
Goal: environment ready. Ensure JDK 21 available; configure Gradle wrapper to 8.14/9.x and Java toolchain 21. Verify: `./gradlew --version` shows wrapper version on JDK 21.

**M1 — Scaffold + two items registered + launches.**
Goal: project compiles, launches, two placeholder items appear. Files: `build.gradle`, `settings.gradle`, `gradle.properties`, `gradle/wrapper/*`, `fabric.mod.json`, `slavemc.mixins.json` (empty), `slavemc.client.mixins.json` (empty), `SlaveMC`, `SlaveMCClient`, `registry/ModItems` (just `slave_key`, `slave_scepter` as plain `Item`), `ModItemGroup`, lang `fr_fr.json`/`en_us.json` (two item names), placeholder item textures + models, mixin JSONs referenced in mod.json. Verify: `./gradlew build` succeeds; `runClient` launches; both items exist in creative tab with names; no console errors.

**M2 — Core registries scaffolding (all stubs compile).**
Goal: every registry class exists and registers at least its skeleton. Files: `ModBlocks`(+`CageBlock`,`MagnetiteBlock` minimal), `ModBlockEntities`(+`CageBlockEntity` empty), `ModComponents`(register `SLAVE_BOND`,`ESCAPE_DAMAGE`), `ModEffects`(empty), `ModMenus`(empty), `ModSounds`(empty), `ModAttachments`(register `CAPTIVE` with `CaptiveData.CODEC` + `KO`), `ModPayloads`(register all payload TYPEs, no handlers yet), `ModGameRules`(all rules), `ModCommands`(register `/slave info` stub), `ModTags`. Plus the whole `state/` package (`CaptiveState`,`CaptiveData`,`RestraintFlags`,`Objective`,`ObjectiveType`,`Anchor`, codecs) and `persistence/SlaveRegistryState` skeleton with codec. Verify: build succeeds; `runServer`; `/slave info @s` prints default CaptiveData (proves attachment + codec roundtrip + command).

**M3 — KO system.**
Goal: players go down instead of dying / via matraque, prone, self-recover, optional loot. Files: `MatraqueItem`(+register+texture/lang), `ko/KoManager`,`KoState`,`KoServerEvents`, `mixin/LivingEntityHurtMixin`, `KoLootMenu`+client `KoLootScreen` (+`ModMenus.KO_LOOT`), `KoStateSyncS2CPayload`,`KoRecoverC2SPayload`(+handlers), client `KoOverlay`, `ClientState`. Verify: hit a second player (use a second client or a villager-stand-in / op `/slave debug ko @s`) → prone + countdown HUD + recover; with `allowKoLooting true`, right-click downed player opens their inventory.

**M4 — Capture pipeline + enslavement + Slave Key.**
Goal: full KO→chains→cage→45s→enslaved with locked copper armor + shackles + key. Files: `SlaveChainsItem`, `CageBlock`/`CageBlockEntity` (occupancy + timer), `capture/CapturePipeline`,`CageProgress`,`EnslavementService`, `restraint/ForcedEquipment`, armor items (`CopperChestplateItem`,`CopperLeggingsItem`,`FootShacklesItem`) + `ModArmorMaterials`, `SlaveKeyItem` with `SLAVE_BOND`, `SlaveStateSyncS2CPayload`. Wire `SlaveRegistryState` writes in `EnslavementService`. Verify: matraque→chains→cage→wait 45s (or lower gamerule to 5s for testing)→anvil sound, copper chest/legs/shackles equipped+locked, Slowness, you receive bound Slave Key; `/slave info` shows ENSLAVED+owner.

**M5 — Equipment lock + restraint enforcement.**
Goal: cursed armor truly unremovable; enslaved can't use weapons; auto-restore. Files: `restraint/EquipmentGuard`, `mixin/SlotMayPickupMixin` (+optional `AbstractContainerMenuClickedMixin`), `event/InteractionBlockers` (Use/Attack/Break callbacks keyed on state+flags). Verify: as enslaved player, try to remove copper armor in inventory → blocked; try to attack with sword (weapons off) → blocked; delete armor via creative → guard restores it next tick.

**M6 — Forced-follow, conga line, anchor leash, `/chaine`.**
Goal: leash-follow and magnetite leash-back. Files: `IronChainLeashItem`, `restraint/ForcedFollow`,`ChainGroup`,`AnchorLeash`, `MagnetiteBlock` anchor recording, `ChainGrabC2SPayload`(+handler), `command/ChainCommand`, scepter `SET_ANCHOR_HERE` path (partial). Verify: chain a captive (`/chaine` or use iron chain) → it follows you; run >maxDistance → it teleports to you; place magnetite, set anchor, walk captive past radius → teleports back inside.

**M7 — Scepter management + dashboard + slave inventory search.**
Goal: full owner control UI. Files: `SlaveScepterItem`, `OpenScepterMenuS2CPayload`,`ScepterDashboardS2CPayload`,`ScepterActionC2SPayload`(+full handler+validation), `SlaveInventoryMenu`+`SlaveInventoryScreen`(+`ModMenus.SLAVE_INVENTORY`), client `ScepterManageScreen`,`ScepterDashboardScreen`+widgets, `CaptiveSnapshot` codec, expand `SlaveCommand` (anchor/maxdist/flag/free). Verify: right-click a slave with scepter → mgmt panel; toggle boulet/weapons/sword-block, set max distance, set anchor, open & search slave inventory, free; shift-right-click → dashboard lists all your captives (players + any test villagers) with live state.

**M8 — Imprisonment + quit handling.**
Goal: imprisoned players fully neutralized; quit punished. Files: `PrisonerChainsItem`, extend `InteractionBlockers` for IMPRISONED, `event/ConnectionEvents` (disconnect flag + reconnect penalty), client `mixin/PauseScreenMixin`, scepter `IMPRISON`/`ENSLAVE_FROM_IMPRISON` actions. Verify: imprison a player → they can't mine/use/attack/interact; while imprisoned the Save-and-Quit button is hidden/disabled (client); disconnect+reconnect while imprisoned → Hunger+Mining Fatigue+Slowness applied on join.

**M9 — Escape tool + objectives + freedom track.**
Goal: slaves can grind escape; objectives advance freedom. Files: `EscapeFileItem` (20s use anim), `EscapeUseC2SPayload`/`EscapeProgressS2CPayload`(+handlers), client `EscapeOverlay`, shackle `ESCAPE_DAMAGE` tooltip, `event/ObjectiveTracker` (block-break/pickup/kill increment), freedom-progress logic in `EnslavementService`/`CaptiveStateManager` (auto-free / mark affranchi), scepter `ADD_OBJECTIVE`/`REMOVE_OBJECTIVE`, dashboard objective rows. Verify: assign "break 10 wood" via scepter → break wood → dashboard progress increments → completing advances freedom (auto-free at goal); as slave, use file over shackles → 20s bar, repeated use raises `ESCAPE_DAMAGE`, faster at night, breaks shackles → freed; owner notified.

**M10 — Polish, recipes, datagen, balance, lang completeness.**
Goal: craftable, localized, tuned. Files: recipes (datagen or JSON) for all items/blocks, loot/models/textures finalized, full `fr_fr`/`en_us`, sound defs if custom, BER `CageRenderer`/`DownedPlayerLayer` (optional), config/gamerule defaults tuned, `package-info` docs for shared API. Verify: craft each item per recipes; all strings localized FR+EN; full playthrough capture→escape works; `./gradlew build` clean with no warnings of note.

Recipes (brief): matraque = stick + iron/copper; slave_chains = iron + chain pattern; prisoner_chains = iron heavier; iron_chain = vanilla chain recipe variant; foot_shackles = iron + copper boots-shaped; copper_chestplate/leggings = copper ingots in armor pattern; escape_file = iron ingot + flint (file shape); cage = iron bars + chains box; magnetite = iron + amethyst/lodestone-like (or compass+netherite analog) — keep cheap-ish for survival.

---

## 12. Risks & recommendations

1. **KO without death (highest risk).** Vanilla death is deeply wired (advancements, statistics, `die()`, totems). Recommendation: intercept at `LivingEntity#hurt` HEAD and *never let health hit 0* (floor to ≥1) for the KO path — this avoids touching `die()` entirely. Fallback: if the exact 1.21.11 method name differs (`hurt` vs `hurtServer`), target the server damage method confirmed at implementation time; secondary fallback is a `GameRules.KEEP_INVENTORY`-style approach where you allow death but cancel drops and re-spawn-in-place — avoid this, it's worse. Gate everything behind `koOnLethal` so it can be disabled if it misbehaves.

2. **Client quit-button mixin (brittle).** Recommendation: make the **server reconnect-penalty the real mechanism**; treat `PauseScreenMixin` as a deterrent only, looked up by translation key with defensive null checks so a mapping change degrades to "button still shows" rather than a crash. Never rely on the client to enforce imprisonment.

3. **Equipment lock robustness.** Binding Curse alone leaks (creative, /clear, death drops, swap-with-cursor edge cases). Recommendation: layer three mechanisms — Binding Curse (baseline) + `Slot#mayPickup` mixin (blocks manual removal) + `EquipmentGuard` tick re-equip/restore (covers everything else). With all three, removal is effectively impossible in survival. Fallback if the mixin is unstable: rely on guard-tick restore alone (slightly visible flicker).

4. **Forced-follow feel.** Pure teleport feels janky; pure velocity lets fast players escape and can cause rubber-banding. Recommendation: hybrid — velocity-pull inside `[followStart, maxDistance]`, hard teleport only past `maxDistance`; tune `pullStrength` and add a small dead-zone so captives don't jitter when stationary. Make `maxDistance`/`pullStrength` gamerule-tunable so it can be adjusted live without recompiling.

5. **Escape-tool UX + balance.** A pure packet-spam file is exploitable and feels flat. Recommendation: use vanilla item-use duration (20s `getUseDuration`, custom `UseAnim`) so the animation/hold is engine-driven and interruptible (moving, damage, unequip cancels), validate the whole session server-side, and store progress on BOTH the shackle component (tooltip) and `CaptiveData.escapeProgress` (authoritative). Night multiplier and per-use amount are gamerules. Fallback: if `finishUsingItem` timing is awkward, drive it via `EscapeUseC2SPayload` + a server-side `TickScheduler` session with the same validation.

6. (Bonus) **State consistency between attachment and SavedData.** Risk of drift (entity says ENSLAVED, registry doesn't list it). Recommendation: funnel ALL state transitions through `CaptiveStateManager` / `EnslavementService`, which write both atomically and re-sync; add a server-start reconciliation pass that drops registry entries whose captive UUID no longer resolves and logs mismatches.

---

### Critical Files for Implementation
- C:\Users\softi.DRAGON\Documents\GitHub\SlaveMC\src\main\java\fr\night\slavemc\state\CaptiveData.java
- C:\Users\softi.DRAGON\Documents\GitHub\SlaveMC\src\main\java\fr\night\slavemc\state\CaptiveStateManager.java
- C:\Users\softi.DRAGON\Documents\GitHub\SlaveMC\src\main\java\fr\night\slavemc\persistence\SlaveRegistryState.java
- C:\Users\softi.DRAGON\Documents\GitHub\SlaveMC\src\main\java\fr\night\slavemc\registry\ModPayloads.java
- C:\Users\softi.DRAGON\Documents\GitHub\SlaveMC\src\main\java\fr\night\slavemc\capture\EnslavementService.java