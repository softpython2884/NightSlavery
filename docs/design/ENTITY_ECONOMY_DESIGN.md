# SlaveMC — Entity AI + Economy Design Document

**Scope:** Villager roles (Worker / Prisoner / Guard) + Economy (Slave Market + Bounties). Consumes shared infrastructure from the "core" architect (captive-state attachment, world registry, Magnetite anchor + Cage blocks, Slave Scepter, networking/menu helpers).

**Stack reminder for the implementing agent:** MC 1.21.11, Java 21, Fabric Loom 1.14, Mojmap names. Package root `fr.night.slavemc`. Mod id `slavemc`.

> **Note on codebase state:** the repository is currently empty (only `.claude/`). This design assumes the core architect's deliverables land first (see "Contract with Core" below). Everything here is additive to that base.

---

## 0. Contract with Core (what I consume / what I need)

I assume Core provides these symbols. The implementing agent must treat these names as the integration surface; if Core names differ, only the import lines change.

**Consumed types (assumed package `fr.night.slavemc.core` / `...captive`):**
- `CaptiveState` enum: `ENSLAVED`, `IMPRISONED` (+ I propose a third logical value `FREE`/none meaning "not captive", represented by attachment absence).
- `CaptiveData` — the per-entity attachment payload (a mutable class stored via `AttachmentType<CaptiveData>`). **I extend this** (see §3). If Core makes it `final`/record, I add a *second* attachment `VillagerJobData` rather than editing theirs — see §3.0 for the decision.
- `AttachmentType<CaptiveData> SlaveAttachments.CAPTIVE` (the registered attachment).
- `CaptiveRegistry extends SavedData` — world registry, with at least:
  - `void add(UUID owner, UUID entity)`, `void remove(UUID owner, UUID entity)`,
  - `Set<UUID> getCaptives(UUID owner)`,
  - `static CaptiveRegistry get(ServerLevel level)` (via `DimensionDataStorage` on the overworld).
- `ModBlocks.MAGNETITE_ANCHOR`, `ModBlocks.CAGE` (Block instances).
- `ModItems.SLAVE_SCEPTER`, `ModItems.SLAVE_KEY` (Item instances). Slave Key is the per-captive ownership token.
- Networking helper conventions: a `record XPayload(...) implements CustomPayload` with `static final CustomPayload.Type<XPayload> TYPE` and a `StreamCodec`. A central `ModPayloads.register()` registering both directions. I follow the identical pattern.
- Menu helper conventions: `MenuType` registered via a helper; server opens menus with `player.openMenu(new SimpleMenuProvider(...))` or an `ExtendedScreenHandlerFactory` carrying extra data. I follow the same.

**Hooks I require FROM core (call these out to the core architect):**
1. **`SlaveOwnership.transfer(ServerLevel, captiveEntityUuid, oldOwner, newOwner)`** — single entry point that (a) updates `CaptiveData.ownerUuid`, (b) updates `CaptiveRegistry` (remove from old set, add to new), (c) invalidates/reissues the **Slave Key** so the buyer gets a valid key and the seller's key is dead. The Slave Market (§ Economy) calls this. If Core doesn't expose it, I implement it in `fr.night.slavemc.economy.OwnershipService` using the registry + attachment + a key-NBT owner-UUID check — **but Key issuance logic is Core's, so I need at minimum a `Core.makeSlaveKey(entityUuid)` factory and a `Core.keyMatches(ItemStack, entityUuid)` predicate.**
2. **`boolean SlaveOwnership.isOwner(Player, Entity)`** — used by guard "RETALIATE/protect owner" targeting and by menu-open permission checks.
3. **A way to open a menu carrying a target entity id** — I'll use `ExtendedScreenHandlerFactory<EntityMenuData>` (Fabric) so the menu knows which villager it controls. If Core already has a generic "entity menu" opener, reuse it.
4. **Attachment auto-sync / dirty marking**: AttachmentRegistry built with `.persistent(codec)` and (for the few fields the client needs) `.syncWith(codec, FabricAttachmentSyncPredicate.all())`. I rely on Fabric's attachment sync for the client-side HUD bits (energy bar, state icon). Confirm Core uses Fabric API ≥ the version where `AttachmentRegistry.Builder#syncWith` exists; otherwise I sync via explicit packets.

---

## 1. AI Architecture Decision

### Decision: **(B) Mixin into `Villager` + inject custom `Goal`s into the existing `goalSelector`/`targetSelector`, gated by the captive attachment. Keep the vanilla `EntityType.VILLAGER`. No custom entity, no entity replacement.**

This is option (B) from the prompt, chosen over (A) custom subclass and (C) custom look-alike entity.

### Justification

- **They start as normal captured villagers.** Capture is "convert-in-place": the core sets the attachment on the *existing* `Villager`. Replacing the entity (A/C) means destroying the captured villager and spawning a new one — you lose `villager.getVillagerData()` (profession/type/level), the trade `MerchantOffers`, the entity UUID (breaks the registry + Slave Key binding), and you risk dupe/desync windows. Convert-in-place preserves **position, profession, trades, biome type, UUID, and the attachment** for free. This is decisive.
- **Persistence is free.** Vanilla `Villager` already saves/loads. The attachment rides along via the Data Attachment API. A custom entity would need full save/load + an `EntityType` registration + spawn-egg/no-spawn handling + datafixers risk. Avoided.
- **Rendering is free.** Vanilla villager renderer, professions, baby state, leashing visuals — all vanilla. (C) would require a renderer + model.
- **Brain conflict is the real risk, and (B) lets us neutralize it surgically.** 1.21 villagers run on the **`Brain`/behavior system**, not `goalSelector` — `Villager.registerGoals()`/`registerBrainGoals` populate a Brain; `goalSelector` is nearly empty (only `FloatGoal` from `Mob`/`PathfinderMob` defaults). So injected `goalSelector` goals would normally be *starved* because the Brain keeps re-issuing walk targets every tick. **Mixin lets us stop the Brain when captive** (see below) so our `goalSelector` goals own movement. A subclass (A) can't easily stop the superclass Brain ticking without the same mixin anyway. So (A) buys nothing over (B) here and costs us a new EntityType + conversion.
- **One code path for "is this a managed villager?"**: `villager.getAttached(CAPTIVE) != null && state != FREE`. Goals all guard on this; a normal wild villager runs vanilla untouched.

### How the Brain is neutralized (the load-bearing mixin detail)

In `VillagerMixin` (targeting `net.minecraft.world.entity.npc.Villager`):

- **`@Inject` at HEAD of `customServerAiStep()`** (the method where Villager ticks its Brain — in Mojmap it's `customServerAiStep()` calling `this.brain.tick(...)` plus gossip/regen/trade cooldown logic). When the villager is a *managed worker or guard*:
  - **`ci.cancel()`** the vanilla method so `brain.tick` and profession behaviors don't run, **but first** call a lightweight replacement that still ticks the bits we want to keep (e.g. `this.getBrain().tick(...)` is skipped; we manually keep `tickHeadTurn`-adjacent housekeeping minimal). For **imprisoned** villagers we also cancel (they only pace via our goal). For **FREE** villagers we do nothing (vanilla runs).
  - Rationale: cancelling `customServerAiStep` stops Brain-driven pathing so our `goalSelector` is authoritative. `Mob.serverAiStep()` still runs `goalSelector.tick()` + `targetSelector.tick()` + `navigation.tick()` normally (that's the base `Mob` path, not the cancelled Villager-specific step).
- **`@Inject` into `registerGoals()`** (TAIL) to add our goals **once**, OR — safer — add goals lazily in a `@Inject` at TAIL of the constructor / on first managed tick, because at `registerGoals()` time the entity isn't yet captive. **Chosen approach:** register *all* our goals at construction TAIL with their own `canUse()` gating on the attachment+state. Goals whose state doesn't match simply return `false` from `canUse()`. This avoids add/remove churn and is the idiomatic Goal pattern.

  Concretely, the mixin's goal-injection helper (`slavemc$installGoals`) does:
  ```
  goalSelector.addGoal(0, new SlaveFloatGoal(self));          // survive water (vanilla already adds Float; keep priority sane)
  goalSelector.addGoal(1, new EatFromSupplyGoal(self));        // worker: refuel when energy low (high prio, interrupts work)
  goalSelector.addGoal(2, new DepositGoal(self));              // worker: unload when inventory full
  goalSelector.addGoal(3, new GuardDefendGoal(self));          // guard: move-to-attack target (set by targetSelector)
  goalSelector.addGoal(4, new ChopTreeGoal(self));             // worker task goals (mutually exclusive via task type)
  goalSelector.addGoal(4, new MineGoal(self));
  goalSelector.addGoal(4, new FarmGoal(self));
  goalSelector.addGoal(5, new GuardPatrolGoal(self));          // guard: walk waypoints
  goalSelector.addGoal(6, new ReturnToAnchorGoal(self));       // all managed: drift back to anchor when idle / out of radius
  goalSelector.addGoal(7, new PrisonerPaceGoal(self));         // imprisoned: wander tiny cell
  goalSelector.addGoal(8, new ManagedLookGoal(self));          // cosmetic look-around when idle (optional)
  // target selector (guard):
  targetSelector.addGoal(1, new GuardHurtByTargetGoal(self));  // retaliate when guard hurt
  targetSelector.addGoal(2, new GuardOwnerHurtByTargetGoal(self)); // protect owner
  targetSelector.addGoal(3, new GuardNearestHostileGoal(self));    // attack hostile mobs (mode-gated)
  ```
  Each goal's `canUse()` first checks `JobAccess.of(self)` (helper reading the attachment) and the relevant state/mode; if not applicable it returns `false`, so a worker never patrols and a guard never chops.

- **`Villager` is a `PathfinderMob`** (via `AbstractVillager` → `AgeableMob` → `PathfinderMob`), so `goalSelector`, `getNavigation()` (a `GroundPathNavigation`), `getMoveControl()`, `getLookControl()` all exist. Good — our goals use the standard `PathfinderMob` toolkit.

- **Leashing:** villagers are leashable (prompt confirms). For "drag captive home" we call `mob.setLeashedTo(player, true)` — that's Core's capture flow, not mine, but guard "follow"/leash interplay: a leashed guard should suspend patrol (`canUse()` returns false while `isLeashed()`).

### Convert-in-place mechanics (capture → managed)

Capture is Core's, but my goals must react. The lifecycle:
1. Player uses Slave Key/Scepter on a wild `Villager` → **Core** sets `CaptiveData{state, owner, …}` attachment and registers in `CaptiveRegistry`. **No entity swap.**
2. From the next tick, `VillagerMixin#customServerAiStep` sees the attachment and cancels the Brain; my goals' `canUse()` become eligible.
3. To **free / sell**: ownership transfer updates the attachment owner (still same entity). To **fully release** (no longer captive): Core removes the attachment → mixin stops cancelling → vanilla Brain resumes (profession behaviors return). My goals self-disable (attachment gone). This is clean precisely because we never replaced the entity.

**Profession handling:** A worker doesn't need a profession, but keeping it is harmless (Brain is off, so it won't restock/work-station). For **guards**, optionally force-clear profession to `none` and lock it (cosmetic) — or leave as-is. Recommendation: leave profession untouched (less surface area); the villager just won't *act* on it because Brain is suspended. Document that captured villagers keep their skin/profession look, which is thematically fine ("a captured farmer now mines for you").

**Edge: baby villagers** — disallow capture-to-work (a baby can't path/break well). Core should gate; if not, my goals add `&& !self.isBaby()`.

---

## 2. Goal-by-Goal Design

All goals live in `fr.night.slavemc.entity.goal`. All take the concrete `Villager self` (passed from the mixin) and read job state via a small accessor `JobAccess` (wraps the attachment; see §3). Movement speed constants in `JobTuning`.

**Shared helpers (in `fr.night.slavemc.entity.ai`):**
- `JobAccess.of(Villager)` → returns the live `VillagerJobData` (or null). Convenience getters: `state()`, `taskType()`, `anchor()`, `radius()`, `energy()`, `depositChests()`, `supplyChests()`, `guardMode()`, `waypoints()`.
- `WorkScanner` — cached block scanning (see §8 perf). Methods: `BlockPos findNearestLog(ServerLevel, center, radius, alreadyClaimed)`, `findNearestMatching(... Predicate<BlockState>)`, `findMatureCrop(...)`. Uses an incremental cursor + per-villager cache + cooldown; returns claimed positions to avoid two villagers (rare here, but future-proof) fighting over a block.
- `MiningController` — encapsulates the **block-breaking progress algorithm** (below). One instance per villager, stored transiently on the goal (or in a transient field on `JobAccess`). Holds `BlockPos target`, `float progress`, `int lastTickActed`.
- `ContainerAccess` — `insert(Container/level@pos, ItemStack)` and `extractFood(...)`; resolves `HopperBlockEntity`-style insertion incl. double chests via `HopperBlockEntity.getContainerAt(level, pos)` (which handles `Container` + composters etc.) and respects sided inventories (`WorldlyContainer`).

### 2.0 The block-breaking progress algorithm (core of the worker)

Vanilla mobs can't mine; we simulate the player break loop deterministically server-side.

**State:** `MiningController { BlockPos target; float progress=0; }` (progress in [0,1)).

**Per-tick (called from `ChopTreeGoal`/`MineGoal`/`FarmGoal#tick` once the villager is in range and facing the target):**

1. **Range gate:** require `self.distanceToSqr(Vec3.atCenterOf(target)) <= REACH_SQ` where `REACH = 3.0` (so `REACH_SQ = 9.0`). If out of reach, the *goal* (not the controller) issues navigation toward an adjacent standable block and returns (no progress this tick).
2. **Validity gate:** `BlockState state = level.getBlockState(target)`. If it changed (no longer the expected block / now air), reset controller (`progress=0`, clear target) and let the goal pick a new target.
3. **Hardness → ticks:** compute break duration like the client does, simplified for tools-as-perfect:
   - `float hardness = state.getDestroySpeed(level, target);`
   - If `hardness < 0` (bedrock/unbreakable) → abandon target.
   - We model the villager as holding an *effective tool*. Simplest robust model: **`destroyTicks = max(1, round(hardness * HARDNESS_TICK_FACTOR / toolMultiplier))`** where `HARDNESS_TICK_FACTOR ≈ 30` (so stone hardness 1.5 → ~45 ticks ≈ 2.25 s, a tree log hardness 2.0 → ~60 ticks; tune in `JobTuning`). `toolMultiplier` from the villager's task config (e.g. an "efficiency" level set in the menu, or a held virtual tool tier 1–4). This avoids depending on a real held ItemStack and on `Player.getDestroySpeed` internals.
   - **Per-tick increment:** `progress += 1f / destroyTicks;`
4. **Animation/feedback every tick:**
   - `self.swing(InteractionHand.MAIN_HAND);` (arm swing — villagers can swing).
   - **Cracking overlay:** `level.destroyBlockProgress(self.getId(), target, (int)(progress*10));` (the 0–9 crack stages). Use a stable breaker id = entity id.
   - Periodically (every 4 ticks) play `state.getSoundType().getHitSound()` at the block.
5. **Completion (`progress >= 1f`):**
   - Clear the crack overlay: `level.destroyBlockProgress(self.getId(), target, -1);`
   - **Harvest with drops captured into the villager inventory** (do NOT use plain `destroyBlock` which scatters drops to ground; we want controlled pickup):
     - Capture drops via loot: `List<ItemStack> drops = Block.getDrops(state, level, target, level.getBlockEntity(target), self, virtualTool);` where `virtualTool` is a synthesized `ItemStack` (e.g. a diamond pickaxe/axe with Silk Touch off, Fortune optional) so logs/ores yield correct items. (`Block.getDrops` is the static loot helper; passing the `self` entity + tool gives tool-conditioned drops like ores → raw ore.)
     - Remove the block: `level.removeBlock(target, false);` then `state.getBlock().destroy(level, target, state);` (fires block-destroy effects) and **spawn break particles/sound**: `level.levelEvent(2001, target, Block.getId(state));` (block-break particle+sound event).
     - **Insert drops into the villager's internal inventory** (`SimpleContainer slaveInventory`, see §3): for each drop, `ItemStack leftover = slaveInventory.addItem(drop);` if leftover non-empty, drop to ground at the villager (`Block.popResource(level, self.blockPosition(), leftover)`), which also flags "inventory full → trigger DepositGoal".
   - **Energy cost:** `JobAccess.of(self).addEnergy(-ENERGY_PER_BLOCK)` (e.g. 1 per block). If energy hits 0 → worker idles (EatFromSupplyGoal takes over).
   - Reset controller, signal the goal to pick the next target (and, for chop, walk up the trunk; for farm, replant).
6. **Stuck handling:** if `progress` hasn't advanced for `STUCK_TICKS` (e.g. path never reached reach) the goal abandons the target, marks it "claimed-bad" for a cooldown in `WorkScanner`, and re-scans. Hard cap `MAX_PATH_FAILS` before the goal stops and the villager returns to anchor (idle), to avoid infinite churn.

**Why capture drops via `Block.getDrops` + manual pickup instead of `destroyBlock` + EntityPickup:** deterministic, no item entities littering the world, no race with despawn, no need for a separate "pick up items" goal. Cleaner and far more performant. (We can *optionally* add a `PickUpNearbyDropsGoal` later for drops knocked off by explosions etc., but it's not required.)

---

### 2.1 `GoToWorkZoneGoal` — folded into task goals (not a standalone goal)

Rather than a separate goal that fights the task goals for control, **each task goal embeds "go to zone" as its first phase**. Reason: a standalone GoTo would `stop()` on arrival and the task goal would re-path, causing oscillation. So `ChopTreeGoal/MineGoal/FarmGoal` each have an internal phase enum `{SEEKING, NAVIGATING, BREAKING, POST(replant)}`. (I keep the *name* in the file list as a shared helper method `WorkNavigation.moveToReach(self, target)` used by all three.)

`WorkNavigation.moveToReach(self, target, speed)`:
- Finds best standable adjacent pos (`target.relative(dir)` over the 4 horizontals + the block itself's top), picks the closest walkable one (`PathNavigation.createPath`), and `self.getNavigation().moveTo(path, speed)`. Faces the block via `self.getLookControl().setLookAt(Vec3.atCenterOf(target))`.

### 2.2 `ChopTreeGoal extends Goal`

Targets: log blocks (`BlockTags.LOGS`) within anchor radius.
- **`canUse()`**: managed worker (`state==ENSLAVED && taskType==CHOP`) AND `energy>0` AND not currently deposit/eat (those higher-priority goals will preempt via `goalSelector` priority anyway) AND `WorkScanner.findNearestLog(level, anchor, radius, claimed) != null`. Sets `this.target` and reserves it. `setFlags(MOVE, LOOK)`.
- **`canContinueToUse()`**: still ENSLAVED+CHOP, energy>0, and (target valid OR more logs exist). 
- **`start()`**: phase=NAVIGATING; `WorkNavigation.moveToReach(self, target, WORK_SPEED)`.
- **`tick()`**:
  - NAVIGATING: if in reach → phase=BREAKING; else if navigation done but not in reach → stuck handling.
  - BREAKING: `MiningController.tick()` (algorithm §2.0). On completion: if the broken block was a log, **continue up the trunk** — check `target.above()`; if it's a connected log, set it as next target (trees are vertical) else re-scan. **Optional replant:** when the base of a tree is cleared and `config.replant`, place a sapling: detect the sapling type from the log type (`OAK_LOG→OAK_SAPLING` via a map), require a sapling in `slaveInventory` (or just synthesize one if config allows "free replant"), and `level.setBlockAndUpdate(basePos, sapling.defaultBlockState())` if the block below is dirt/grass and the spot is air.
- **`stop()`**: clear crack overlay (`destroyBlockProgress(id,target,-1)`), release claim, reset controller, stop navigation.
- **Leaves:** optionally also break leaves around felled logs for apples/saplings — *off by default* (perf). Saplings for replant come from drops or config.

### 2.3 `MineGoal extends Goal`

Targets: a **configured set of block types** (the menu lets the owner pick "ores" preset or a specific block id list) within the zone; or "mine everything except a blacklist" within a 3D box (zone center ± radius, plus a vertical range param `minY..maxY`).
- **`canUse()`**: ENSLAVED+MINE, energy>0, `WorkScanner.findNearestMatching(level, anchor, radius, state -> config.targetPredicate.test(state) && state.getDestroySpeed>=0) != null`.
- Same NAVIGATING/BREAKING loop. **No trunk-follow**; after each block, re-scan for nearest target (cursor-cached).
- **Descending/strip-mine behavior (optional, v2):** if target predicate is "dig down to layer", allow breaking the block under the villager and stepping down — *risky* (fall, lava). **Recommendation:** v1 = only break blocks the villager can reach while standing on solid ground within the zone (no self-tunneling downward). Document as a known limitation; "pre-dig the shaft, villager clears exposed ores." This sidesteps the hardest pathfinding/danger cases.
- **Hazard guard:** never break a block if doing so would expose the villager to lava/void adjacent (`MiningController` checks neighbors of target for `LAVA`/`FIRE`; if so, skip that target). Keeps the villager alive.
- **`stop()`**: as ChopTree.

### 2.4 `FarmGoal extends Goal`

Targets: mature crops (`CropBlock` where `state.getValue(CropBlock.AGE) == maxAge`, plus `NetherWart`, `Beetroot`, etc. via a small registry of `(block → isMature predicate, → replantState)`).
- **`canUse()`**: ENSLAVED+FARM, energy>0, `WorkScanner.findMatureCrop(...) != null`.
- **`tick()`**: NAVIGATING to the crop's adjacent standable tile; on reach, **harvest is instant-ish** (crops have ~0 hardness) — still run through `MiningController` for uniformity, but `destroyTicks` will be 1–2, so effectively immediate. Capture drops to inventory. **Replant:** after harvest, `level.setBlockAndUpdate(pos, replantState)` (age 0) **if** a seed of that type is available in `slaveInventory` (consume one) — seeds come from the harvest drops themselves (wheat drops seeds), so the loop is self-sustaining; if no seed, leave tilled soil empty.
- **Bonemeal (optional):** if config + bonemeal in inventory, apply to speed growth. Off by default.
- **`stop()`**: as others.

### 2.5 `DepositGoal extends Goal`

- **`canUse()`**: managed worker AND (`slaveInventory` is "full enough" — ≥ `DEPOSIT_THRESHOLD` occupied slots, e.g. ≥ 80% — OR a forced-deposit flag set when a drop overflowed) AND `depositChests` non-empty AND at least one deposit chest currently has space. Picks `targetChest` = nearest reachable deposit chest with space. **Higher priority (2) than task goals (4)** so a full worker stops mining and unloads.
- **`canContinueToUse()`**: inventory still non-empty AND targetChest still valid/has space.
- **`start()`**: navigate to within reach of `targetChest`.
- **`tick()`**: on reach, transfer items: iterate `slaveInventory` slots, for each stack `ContainerAccess.insert(level, targetChest, stack)`; play `BlockSoundGroup`/chest-open sound + `level.blockEvent` for chest lid animation (`ChestBlockEntity` reacts to block events 1). Stop when inventory empty or chest full (then pick next chest, or give up and return to work if all full — and surface a "deposit full" status for the dashboard/HUD).
- **`stop()`**: stop navigation; reset forced-deposit flag.
- **Insertion detail:** support double chests, barrels, hoppers, and **the Magnetite-anchored "deposit" being any `Container`**. Use `HopperBlockEntity.getContainerAt(level, x,y,z)` to resolve the `Container` (handles double chests + composters), then a standard `addItem`-style insertion that respects `Container.canPlaceItem` and `WorldlyContainer.canPlaceItemThroughFace`.

### 2.6 `EatFromSupplyGoal extends Goal`

- **`canUse()`**: managed worker AND `energy <= EAT_THRESHOLD` (e.g. ≤ 20%) AND `supplyChests` non-empty AND some supply chest contains food (`ItemStack.has(DataComponents.FOOD)` / `item.getFoodProperties() != null`). **Highest task-tier priority (1)** so a hungry worker abandons everything to eat. Picks nearest supply chest with food.
- **`canContinueToUse()`**: `energy < ENERGY_FULL` AND chest still has food AND not yet "full".
- **`start()`**: navigate to supply chest.
- **`tick()`**: on reach, **extract one food item** (`ContainerAccess.extractFood(level, chest)` → removes 1 from a food stack), then "eat": play `eat` sound + eating particles (`self.playSound(SoundEvents.GENERIC_EAT)`, spawn `ItemParticleOption`), wait `EAT_DURATION` ticks (e.g. 32, like vanilla eating), then `JobAccess.addEnergy(+foodEnergyValue)` where `foodEnergyValue` ∝ the food's nutrition (`FoodProperties.nutrition()` * factor). Repeat until energy full or no food. 
- **`stop()`**: stop navigation.
- **No-food failure:** if `supplyChests` empty or all foodless → goal can't start; worker stays idle (task goals also blocked by `energy<=0`), and we set a status flag `STARVING` (shown on HUD/dashboard) so the owner knows to refill. Worker does **not** take damage (it's a captive, keep it simple) — it just stops producing. (Optionally apply slowness/sadness particle for flavor.)
- **Why energy gates everything:** ChopTree/Mine/Farm `canUse()` all require `energy>0`. EatFromSupply is the only thing that can run at `energy==0` besides ReturnToAnchor. This guarantees the feeding loop.

### 2.7 `ReturnToAnchorGoal extends Goal`

- **`canUse()`**: managed (worker OR guard-holding) AND not doing any higher-priority goal AND `self.distanceToSqr(anchor) > (radius+LEASH_SLACK)^2` (wandered out) OR "idle with nothing to do" (no work targets, energy ok) for `IDLE_GRACE` ticks. Lowest worker priority (6). Acts as the soft leash to the Magnetite anchor.
- **`tick()`**: navigate toward a random point within `radius*0.5` of anchor; on arrival, stop. Prevents drift and keeps the villager visually "tethered" to its work-zone without a real leash.
- **Hard clamp fallback:** a mixin tick safety net: if `distanceToSqr(anchor) > (radius*2)^2`, **teleport** back to anchor (`self.teleportTo`/`moveTo`) — covers pathing-stuck-outside-zone. Logged/throttled.

### 2.8 Guard goals (in `entity.goal`)

**Movement / patrol:**

`GuardPatrolGoal extends Goal`
- **`canUse()`**: managed guard AND `guardMode` allows movement (i.e., NOT `STAY_IMMOBILE`) AND has ≥1 waypoint AND no active attack target (target selector empty). If exactly 1 waypoint → "hold position" (navigate to it, then idle there). If ≥2 → patrol rounds.
- **`start()`**: set `currentWaypointIndex` (nearest waypoint first), navigate to it.
- **`tick()`**: on reaching current waypoint, advance index (wrap around for a loop; or ping-pong — config), navigate to next. Pause `HOLD_TICKS` at each (a guard "stands watch"). Face outward (look around).
- **`canContinueToUse()`**: still guard, mode allows move, no target.
- **`stop()`**: stop navigation (e.g., when a target appears, GuardDefendGoal preempts).
- **`STAY_IMMOBILE` mode:** this goal returns false; instead a tiny `GuardHoldGoal` (or just ReturnToAnchor) keeps it at its single assigned spot; movement disabled means it won't chase even when attacking (it'll only attack in-range targets / shoot ranged).

**Combat — target selection (`targetSelector`):**

`GuardHurtByTargetGoal extends HurtByTargetGoal` (subclass vanilla)
- Constructed with `self`; **`canUse()`** = super AND managed guard AND mode ∈ {RETALIATE, ATTACK_HOSTILES} (i.e., not pure passive). Retaliates against whoever hit the guard (incl. players). `setAlertOthers()` optionally to alert nearby owner-guards. Respects "don't target owner" — override to exclude `OwnershipService.isOwner(attacker, self)`.

`GuardOwnerHurtByTargetGoal extends TargetGoal` (modeled on vanilla `OwnerHurtByTargetGoal` for tamables, reimplemented for our ownership)
- Tracks `owner = OwnershipService.getOwner(self)` (a `Player` if online & nearby). **`canUse()`**: guard AND mode==RETALIATE (protect owner) AND `owner.getLastHurtByMob() != null` AND that attacker is valid/alive/in range AND not another owned guard. Sets it as target. This is the "attack players who attack the owner" requirement.
- Also a companion `GuardOwnerHurtTargetGoal` (attack whatever the owner is attacking) — optional, include behind RETALIATE for "assist owner."

`GuardNearestHostileGoal extends NearestAttackableTargetGoal<Monster>` (parametrized on `Monster`)
- **`canUse()`**: guard AND mode==ATTACK_HOSTILES AND a `Monster` (or configured hostile set) within `GUARD_SCAN_RANGE` and within leash/zone (don't chase across the world — clamp target search to anchor radius + slack). Excludes creepers-too-close optional. Sets target.

**Combat — execution (`goalSelector`):**

`GuardDefendGoal` — a *dispatcher* that runs whichever attack style matches the guard's equipped weapon:
- **`canUse()`**: guard AND `self.getTarget() != null && target.isAlive()`.
- On `start()`, inspect main-hand item:
  - **Melee** (sword/axe/empty): behave like vanilla `MeleeAttackGoal` — navigate to target (unless STAY_IMMOBILE, then only attack if already in reach), and when in reach + attack cooldown ready, `self.swing()` + `self.doHurtTarget(target)` (deals weapon damage; villagers can deal damage via `doHurtTarget`). Apply enchantments via vanilla damage path.
  - **Bow** (`BowItem`): behave like `RangedBowAttackGoal` — requires `self instanceof RangedAttackMob`. **Problem:** vanilla `Villager` does NOT implement `RangedAttackMob`. **Solution:** make our mixin implement the interface: `@Implements`/`@Mixin` adds `RangedAttackMob` to `Villager` with `performRangedAttack(LivingEntity target, float power)` that spawns an `Arrow` like `AbstractSkeleton.performRangedAttack` does (compute arrow, set velocity toward target, `level.addFreshEntity`). Then GuardDefendGoal delegates to an internal bow sub-controller mirroring `RangedBowAttackGoal` (start drawing via `self.startUsingItem(MAIN_HAND)`, after draw ticks release + `performRangedAttack`).
  - **Crossbow** (`CrossbowItem`): mirror `RangedCrossbowAttackGoal` — requires `CrossbowAttackMob`. Same approach: mixin implements `CrossbowAttackMob` on `Villager` (`setChargingCrossbow`, `shootCrossbowProjectile`, `performCrossbowAttack`, `getProjectile`). Sub-controller charges then fires.
- **`tick()`** dispatches to the active sub-controller; faces target via `getLookControl`. Movement suppressed if `guardMode==STAY_IMMOBILE` (only fires if target in range/LoS for ranged, or in reach for melee).
- **`stop()`**: clear target if dead/out-of-range; resume patrol.

**Equipment application:** when the owner equips the guard via menu, server sets `self.setItemSlot(EquipmentSlot.MAINHAND/HEAD/CHEST/LEGS/FEET/OFFHAND, stack)` and `self.setDropChance(slot, 0f)` (so it doesn't drop gear on death unless we want it to). Villagers render held/worn equipment (they're `Mob`, which supports armor slots & hand items in rendering). Enchantments on the gear automatically affect `doHurtTarget`/armor via vanilla. Shield in offhand: villagers can hold it; **active blocking** requires the mob to "use" the shield — optional v2 (`self.startUsingItem(OFF_HAND)` when target is attacking). v1: shield is cosmetic + counts toward `getArmorValue` indirectly? (Shields don't add armor; they need active block.) **Recommendation:** v1 shield = cosmetic; document that active shield-blocking is a v2 enhancement.

### 2.9 `PrisonerPaceGoal extends Goal`

- **`canUse()`**: managed AND `state==IMPRISONED`. Confines movement to a tiny box around the cage anchor (`PRISON_RADIUS` ~ 2 blocks).
- **`tick()`**: every `PACE_INTERVAL` pick a random walkable pos within `PRISON_RADIUS` of anchor and `getNavigation().moveTo(...)` at slow speed; look sad (occasional head shake / `VillagerProfession`-independent). This is the only movement goal active for prisoners (all worker/guard goals `canUse()`==false because state!=ENSLAVED and not guard).
- **Confinement clamp:** mixin tick: if a prisoner's `distanceToSqr(anchor) > PRISON_RADIUS^2 + slack` → teleport back (covers cage gaps). The **value-generation** (potato/poster) is NOT a Goal — it's a **mixin tick counter** (see §2.10) so it runs regardless of pathing.

### 2.10 Prisoner value generation (mixin tick, not a goal)

In `VillagerMixin#customServerAiStep` replacement, when `state==IMPRISONED`:
- Increment `data.prisonerProgress++` each tick (only while a *player/owner is "responsible"* — simplest: always tick; optionally only tick when chunk is loaded, which it is if ticking).
- **Mode A (POTATOES):** every `POTATO_INTERVAL` ticks (e.g. 6000 = 5 min), produce `N` potatoes: find the **prisoner output container** (a chest the owner designated as the prisoner's "harvest" chest — stored in `data.depositChests[0]` reused, or a dedicated `prisonOutputPos`) and `ContainerAccess.insert(potato xN)`. If full or none set, drop at the cage or just skip (and set status). Reset progress.
- **Mode B (WANTED POSTER):** maintain `data.posterTier` that **increases with cumulative imprisonment time**: every `POSTER_TIER_INTERVAL` ticks (e.g. 18000 = 15 min) `posterTier = min(posterTier+1, MAX_TIER)`. Every `POSTER_INTERVAL` (e.g. 12000 = 10 min) produce **one Wanted Poster item** stamped with the current tier (NBT/`DataComponents.CUSTOM_DATA` storing `tier` + maybe the prisoner's name/profession for flavor + `villagerUuid`), inserted into the output chest (or dropped). Higher tier = redeemable for more emeralds at the market.
  - **Tier model:** `tier ∈ [1..5]`. Redemption value `emeralds = BASE * tier` (e.g. BASE=2 → 2/4/6/8/10) or a table in `EconomyTuning`. Tier shown in item name color (white→green→blue→purple→gold) and lore "Avis de recherche — Niveau N".
- **Mode select:** `data.prisonMode ∈ {POTATOES, POSTERS}`, default configurable (server config) and overridable per-prisoner via the prisoner menu (opened by Scepter on an imprisoned villager). Also `prisonOutputPos` settable there.

---

## 3. Data Model Additions

### 3.0 Decision: extend Core's `CaptiveData` vs. a separate `VillagerJobData`

**Decision:** keep my villager-specific job fields in a **separate attachment `VillagerJobData`** registered by me, *layered on top of* Core's `CaptiveData` (which holds state + owner + anchor + radius — the shared captive concepts). 

Rationale: (1) decoupling — I don't have to edit Core's serializer; (2) Core's `CaptiveData` is shared with the *player-captive* half (the other architect's slaves are players, who can't have villager job fields); (3) villager-only fields (energy, task config, guard waypoints, prisoner timers) don't belong on player captives. **Shared fields (state, owner, anchor, radius) stay in `CaptiveData`; villager-job fields go in `VillagerJobData`.** If Core would rather have one blob, merge is trivial — but separation is cleaner.

`VillagerJobData` is set when a captured villager is assigned a role (worker/guard) or imprisoned-with-output. Absent for player captives and for un-configured fresh captures (defaults applied lazily).

### 3.1 `VillagerJobData` (attachment payload) — `fr.night.slavemc.entity.data`

A mutable class with a `Codec`/`StreamCodec` for persistence + selective sync. Fields:

**Common / role discriminator**
- `JobRole role` — enum `{NONE, WORKER, GUARD, PRISONER}` (PRISONER mirrors `CaptiveState.IMPRISONED`; WORKER/GUARD imply ENSLAVED). Source of truth for which goals apply. (We keep both this and Core's `CaptiveState`; on assignment we set both consistently. A validator asserts they agree.)

**Worker fields**
- `WorkTaskType taskType` — enum `{NONE, CHOP, MINE, FARM}`.
- `TaskConfig taskConfig` — small record: `{ List<ResourceLocation> targetBlocks (for MINE), boolean replant, int minY, int maxY, int toolTier (1..4) }`. (Chop uses LOGS tag; Farm uses crop registry; Mine uses targetBlocks.)
- `int energy` (0..ENERGY_MAX, e.g. 0..100). **Synced to client** for the HUD bar.
- `WorkerStatus status` — enum `{IDLE, WORKING, DEPOSITING, EATING, STARVING, DEPOSIT_FULL, STUCK}` — **synced** (HUD + dashboard).
- `List<BlockPos> depositChests` (output chests).
- `List<BlockPos> supplyChests` (feeding chests).
- (anchor + radius come from Core's `CaptiveData`; if Core doesn't store radius, add `int workRadius` here.)

**Guard fields**
- `GuardMode guardMode` — enum `{STAY_IMMOBILE, RETALIATE, ATTACK_HOSTILES}` (combine as needed; could be a flag set `EnumSet`, but a single enum with documented semantics is simpler: STAY_IMMOBILE = passive+hold; RETALIATE = defends self+owner, may chase a bit; ATTACK_HOSTILES = also proactively hunts monsters in zone. RETALIATE+ATTACK can be a 4th value `RETALIATE_AND_HOSTILES`). **Synced** (HUD icon).
- `List<BlockPos> waypoints` (patrol points; size 1 = hold).
- `boolean patrolLoop` (loop vs ping-pong).
- (equipment is stored on the entity's vanilla equipment slots, not here.)

**Prisoner fields**
- `PrisonMode prisonMode` — `{POTATOES, POSTERS}`.
- `int prisonerProgress` (tick counter toward next output).
- `int posterTier` (1..MAX_TIER).
- `BlockPos prisonOutputPos` (nullable; chest for potatoes/posters).

**Transient (NOT serialized)** — held in non-persistent fields or a side-map keyed by entity, reset on load:
- `MiningController` current target+progress.
- `WorkScanner` cursor + claimed-bad cooldown map.
- pathfail counters, eat-timer, patrol index, hold-timer.
> Implementation note: transient AI state can live as plain fields on the **Goal instances** (recreated each `start()`), or on a `@Unique` field added to `Villager` via mixin. Prefer Goal-local fields; only the cross-goal bits (e.g., "forced deposit" flag) go on a `@Unique` mixin field.

### 3.2 The villager's internal inventory (`slaveInventory`)

A `SimpleContainer slaveInventory` of `WORKER_INV_SIZE` (e.g. 27) added to `Villager` via **`@Unique` mixin field**, **persisted** through the attachment OR via mixin into `Villager#addAdditionalSaveData`/`readAdditionalSaveData` (write a `ListTag` of items under key `slavemc:Inventory`). 
**Recommendation:** persist it through the mixin save/load hooks (simplest, co-located with the entity, no codec gymnastics). Provide accessor `((SlaveInventoryHolder) villager).slavemc$getInventory()` via a `@Unique` + a small duck interface `SlaveInventoryHolder` implemented by the mixin so goals can fetch it without casting to the mixin class.

### 3.3 Block-entity data (Slave Market)

`SlaveMarketBlockEntity` data (saved via `BlockEntity#saveAdditional/loadAdditional`):
- No persistent "inventory" required for transactions (transactions are immediate emerald exchanges via the menu), but store:
  - `UUID lastSeller` (optional, for logs),
  - `List<MarketListing>` if we support *passive listings* (a captive listed for sale at a price that another player can buy later). **Recommendation:** v1 = direct transfer only (seller present), so no persistent listings — keeps it simple. v2 = persistent listings stored here. Document the toggle.
- For **bounty redemption** the market needs no stored state — it consumes Wanted Posters from the menu and pays emeralds.

### 3.4 Cage block-entity data

Cage is Core's block, but if I drive prisoner output through a cage-adjacent chest, I need no cage BE data myself — `prisonOutputPos` lives in `VillagerJobData`. If Core's Cage has a BE, I only *read* it (e.g., to find the anchor). **No additions required from me** beyond what Core defines; note this dependency.

---

## 4. File-by-File Class List

Base package `fr.night.slavemc`. (C) = client-only (registered in client entrypoint / `@Environment(CLIENT)`).

### entity (mixin + accessors)
- `mixin/VillagerMixin` — `@Mixin(Villager.class)`. Installs goals/targets at construct TAIL; cancels/replaces `customServerAiStep` for managed states; drives prisoner value-generation tick + confinement/anchor clamps; implements `RangedAttackMob`/`CrossbowAttackMob` for guard ranged attacks; adds `@Unique SimpleContainer slaveInventory` + forced-deposit flag + transient holders; hooks `addAdditionalSaveData`/`readAdditionalSaveData` to persist `slaveInventory`. Implements duck interfaces `SlaveInventoryHolder`, `RangedAttackMob`, `CrossbowAttackMob`.
  - key methods: `slavemc$installGoals(GoalSelector, GoalSelector)`, `slavemc$serverAiReplacement(CallbackInfo)`, `slavemc$tickPrisoner(VillagerJobData)`, `slavemc$clampToAnchor(...)`, `performRangedAttack(LivingEntity,float)`, `performCrossbowAttack(...)`, `slavemc$getInventory()`.
- `entity/SlaveInventoryHolder` — duck interface: `SimpleContainer slavemc$getInventory()`, `boolean slavemc$consumeForcedDeposit()`, `void slavemc$flagForcedDeposit()`.

### entity.data
- `entity/data/VillagerJobData` — the attachment payload (§3.1) + nested enums OR separate enum files: `JobRole`, `WorkTaskType`, `WorkerStatus`, `GuardMode`, `PrisonMode`. Holds `TaskConfig`. Provides `Codec` + `StreamCodec`. Methods: getters/setters, `addEnergy(int)`, `withDefaults(role)`, validation.
- `entity/data/TaskConfig` — record (targetBlocks, replant, minY, maxY, toolTier) + codec.
- `entity/data/SlaveAttachmentsExt` — registers `AttachmentType<VillagerJobData> JOB` (persistent + synced subset). (If Core owns all attachment registration, fold into Core's registrar; otherwise my own `AttachmentRegistry.create(...)` in mod-init.) Static `JOB` handle + `get(Villager)`/`getOrCreate(Villager, role)` helpers.

### entity.ai (helpers)
- `entity/ai/JobAccess` — read/write facade over `CaptiveData` + `VillagerJobData` for goals. Static `of(Villager)`; instance getters listed in §2.
- `entity/ai/WorkScanner` — cached zone block scanning (§8). Methods in §2.0. Holds per-villager cursor + claimed-bad map (transient, keyed by entity id in a `WeakHashMap` or stored on mixin field).
- `entity/ai/MiningController` — block-break progress algorithm (§2.0). `tick(level, self, JobTuning)`, `setTarget(BlockPos, BlockState)`, `reset()`, `isComplete()`.
- `entity/ai/WorkNavigation` — `moveToReach(...)`, `bestAdjacentStand(...)`, reach checks.
- `entity/ai/ContainerAccess` — `insert(...)`, `extractFood(...)`, double-chest/sided resolution; chest open/close block-events.
- `entity/ai/CropRegistry` — map crop block → (isMature, replantState, seedItem). For FarmGoal.
- `entity/ai/SaplingRegistry` — map log block → sapling item/state. For ChopTree replant.
- `entity/ai/JobTuning` — all worker/prisoner numeric constants (energy, intervals, hardness factor, thresholds, speeds). One place to balance.

### entity.goal (worker)
- `entity/goal/ChopTreeGoal` (§2.2)
- `entity/goal/MineGoal` (§2.3)
- `entity/goal/FarmGoal` (§2.4)
- `entity/goal/DepositGoal` (§2.5)
- `entity/goal/EatFromSupplyGoal` (§2.6)
- `entity/goal/ReturnToAnchorGoal` (§2.7)
- `entity/goal/SlaveFloatGoal` — thin `FloatGoal`-equivalent gated to managed (or just reuse vanilla `FloatGoal`; include only if priority management needs it).

### entity.goal (guard)
- `entity/goal/GuardPatrolGoal` (§2.8)
- `entity/goal/GuardDefendGoal` (§2.8 dispatcher: melee/bow/crossbow sub-controllers as private static inner classes or separate files `GuardMeleeController`, `GuardBowController`, `GuardCrossbowController`)
- `entity/goal/target/GuardHurtByTargetGoal`
- `entity/goal/target/GuardOwnerHurtByTargetGoal`
- `entity/goal/target/GuardOwnerHurtTargetGoal` (assist owner; optional)
- `entity/goal/target/GuardNearestHostileGoal`

### entity.goal (prisoner)
- `entity/goal/PrisonerPaceGoal` (§2.9)

### menu (server menus)
- `menu/WorkerControlMenu extends AbstractContainerMenu` — backs the worker control screen. Carries the target villager id; exposes synced fields via `DataSlot`/the payload approach (we mostly drive via C2S payloads, see §6). Holds *no* item slots (it's a config menu) OR optionally surfaces the deposit/supply chest *as slots* — **Recommendation:** config-only menu, no slots; the menu just relays button/field actions. Methods: `stillValid`, `quickMoveStack` (no-op), validation of owner.
- `menu/GuardControlMenu extends AbstractContainerMenu` — guard config + **equipment slots** (6 slots mapped to the villager's equipment so the owner can drag armor/weapon in). `quickMoveStack` moves player-inv ↔ equipment slots; on slot change → apply to entity equipment server-side. Validates item types (only armor in armor slots, weapon in mainhand).
- `menu/PrisonerControlMenu extends AbstractContainerMenu` — prisoner mode select + output-chest set. Config-only.
- `menu/SlaveMarketMenu extends AbstractContainerMenu` — market: a slot for inserting a **Slave Key** (the captive being sold) + a slot for **Wanted Posters** (bounty redemption) + emerald in/out display. Methods: `sellCaptive`, `redeemPoster`, validation.
- `menu/MenuOpener` — server-side helpers `openWorkerMenu(ServerPlayer, Villager)`, `openGuardMenu`, `openPrisonerMenu`, `openMarketMenu(ServerPlayer, BlockPos)`. Each builds an `ExtendedScreenHandlerFactory` carrying the entity id / market pos. (Mirrors Core's menu-helper pattern.)
- `menu/EntityMenuData` / `MarketMenuData` — records sent to the client to construct the screen (entity id, current job snapshot for worker/guard/prisoner; market pos). With `StreamCodec`.

### client.screen (C)
- `client/screen/WorkerControlScreen extends AbstractContainerScreen<WorkerControlMenu>` (C) — UI: anchor-set button (enter "anchor mode" → next block click sets anchor; or set-to-current), radius slider, task dropdown (CHOP/MINE/FARM) + task-specific options (replant toggle, ore picker, Y range), "set deposit chests"/"set supply chests" buttons (enter selection mode), energy bar, status text. Emits C2S payloads.
- `client/screen/GuardControlScreen` (C) — equipment slots render, mode selector (3–4 buttons), waypoint add/clear buttons + loop toggle, "set hold position" button.
- `client/screen/PrisonerControlScreen` (C) — mode toggle (potatoes/posters), output-chest set button, tier/progress readout.
- `client/screen/SlaveMarketScreen` (C) — Slave Key slot, price field (seller) / buy button (buyer), Wanted Poster slot + "redeem" button showing computed emerald value, balance display.
- `client/SlaveMcClient` (C) — client entrypoint: register `MenuScreens.register(...)` for all menu types, register S2C payload receivers (status/energy push, "enter selection mode" ack, market result), register client-side "selection mode" handler (intercept block/entity clicks while a screen requested a position pick — actually done via a transient client state + a use-block event that sends a C2S `SetPositionPayload`).
- `client/SelectionModeHandler` (C) — when a screen asks the player to "click a block to set anchor/deposit/supply", this enters a mode, shows an overlay hint, captures the next `UseBlockCallback`/`AttackBlock` and sends the chosen `BlockPos` via C2S, then exits mode.

### block + blockentity (Slave Market)
- `block/SlaveMarketBlock extends Block` (or `BaseEntityBlock`) — `use`/`useWithoutItem` opens `SlaveMarketMenu` server-side; has a `BlockEntity`. Renders as a market stall (model/texture). Drops itself.
- `block/entity/SlaveMarketBlockEntity extends BlockEntity` — holds optional listing/log data (§3.3); `save/loadAdditional`.
- `block/ModBlocksEconomy` — registers `SLAVE_MARKET` Block + Item (BlockItem) + `BlockEntityType<SlaveMarketBlockEntity>`. (If Core has a central `ModBlocks`, register there; else my own registrar merged in init.)

### item (Wanted Poster + any economy items)
- `item/WantedPosterItem extends Item` — the "avis de recherche". Stores `tier` (+ flavor) in `DataComponents.CUSTOM_DATA`. `appendHoverText` shows tier/value in fr_fr; name color by tier. Static helpers `make(tier, name)`, `getTier(stack)`, `getValue(stack)`.
- `item/ModItemsEconomy` — registers `WANTED_POSTER` (and any market tokens). (Merge into Core's `ModItems` if present.)

### economy (logic)
- `economy/OwnershipService` — `transfer(...)`, `isOwner(...)`, `getOwner(...)` (consumes Core hooks; implements market transfer + Slave Key reissue path). 
- `economy/MarketService` — price validation, emerald debit/credit (`player.getInventory()` emerald count + insert/extract; or integrate a Core economy/balance if one exists — **ask Core**; fallback = physical emeralds), `sellCaptive(seller, buyerOrSelf, entityUuid, price)`, `redeemPoster(player, stack)` → emeralds by tier.
- `economy/EconomyTuning` — poster tier→value table, default market fees, emerald item ref.

### network (payloads)
- `network/ModPayloadsAi` — registers all my payloads (both directions) via `PayloadTypeRegistry` + `ServerPlayNetworking`/`ClientPlayNetworking` receivers. (Merge into Core's `ModPayloads` if it's the single registrar.)
- payload records (each `implements CustomPayload`, with `TYPE` + `StreamCodec`): see §6.

### registry / init
- `SlaveMcEntityEconomyInit` — my init entrypoint (or methods called from Core's main `ModInitializer`): register attachment, menus, blocks/BE, items, payloads, sounds, tags. **If the mod has one `ModInitializer`,** these are `static void init()` calls invoked from it; I expose `EntityAiModule.init()` + `EconomyModule.init()`.
- `Tags` additions: `slavemc:guard_weapons` (optional), reuse vanilla `BlockTags.LOGS`, crop detection via blocks. Item tag `slavemc:worker_food` (optional override of vanilla food detection).

---

## 5. Registries Checklist

**Items** (`ModItemsEconomy` / merged):
- `WANTED_POSTER` (`WantedPosterItem`, stack size 16, with components).
- `SLAVE_MARKET` BlockItem (from block registration).
- (Slave Key / Scepter are Core's — not re-registered.)

**Blocks + BlockEntities** (`ModBlocksEconomy`):
- `SLAVE_MARKET` (`SlaveMarketBlock`) + its `BlockItem`.
- `BlockEntityType<SlaveMarketBlockEntity> SLAVE_MARKET_BE` (built with `.of(SlaveMarketBlockEntity::new, SLAVE_MARKET)`).
- (Magnetite anchor + Cage are Core's.)

**EntityTypes:**
- **NONE.** We reuse vanilla `EntityType.VILLAGER` (architecture decision B). No custom entity registered. (Arrows/projectiles for guards reuse vanilla `EntityType.ARROW`/`SPECTRAL_ARROW`.)

**MenuTypes** (registered via `Registry.register(BuiltInRegistries.MENU, ...)` using `ExtendedScreenHandlerType` from Fabric so the factory receives data):
- `WORKER_CONTROL_MENU`
- `GUARD_CONTROL_MENU`
- `PRISONER_CONTROL_MENU`
- `SLAVE_MARKET_MENU`

**CustomPayloads** (see §6 for fields/direction) — registered in `PayloadTypeRegistry.playC2S()/playS2C()`:
- C2S: `SetAnchorPayload`, `SetWorkRadiusPayload`, `SetTaskPayload`, `SetChestPayload` (deposit/supply/prison-output, discriminated), `SetGuardModePayload`, `GuardWaypointPayload` (add/clear/loop), `SetGuardEquipmentPayload` (if not handled purely via menu slots), `SetPrisonModePayload`, `MarketSellPayload`, `MarketRedeemPosterPayload`, `RequestJobSnapshotPayload`.
- S2C: `JobSnapshotPayload` (full job state for screen init), `JobStatusUpdatePayload` (energy + status + guardMode live updates), `EnterSelectionModePayload` (tell client to capture next block click for a given purpose), `MarketResultPayload` (success/fail + message + new balance).
> Note: much of worker/guard state is also delivered via the **synced attachment** (energy/status) so HUD works without an open screen; the payloads above are for the *screen* + commands.

**SoundEvents** (`ModSounds`, optional but nice; else reuse vanilla):
- `slavemc:villager_work` (loop-ish work grunt) — optional; can reuse `SoundEvents.VILLAGER_WORK_*` profession sounds or generic dig sounds.
- `slavemc:market_sell` (cha-ching) — optional; reuse `SoundEvents.VILLAGER_TRADE` / `UI_BUTTON_CLICK`.
- `slavemc:poster_redeem` — optional; reuse `SoundEvents.PLAYER_LEVELUP`.
- Recommendation: **reuse vanilla sounds in v1**, register custom ones only if assets exist. (Block-break uses vanilla via `levelEvent(2001)`.)

**Tags:**
- Use vanilla `BlockTags.LOGS` (chop), `BlockTags.CROPS`/explicit crop set (farm).
- Optional `slavemc:mineable_targets` block tag for the MINE "ores preset".
- Optional `slavemc:worker_food` item tag (else use `DataComponents.FOOD` presence).
- Optional `slavemc:guard_weapons`, `slavemc:guard_armor` for menu slot validation (else use `instanceof ArmorItem`/`SwordItem/BowItem/CrossbowItem`).

**Data attachments:**
- `JOB` (`AttachmentType<VillagerJobData>`), persistent + synced subset.

---

## 6. Networking Packets (CustomPayloads)

All server-authoritative. C2S handlers run on the server thread (`context.player().server.execute(...)`), validate **ownership** (`OwnershipService.isOwner(player, villager)`) and **proximity** (player within interaction range of the entity/market) before mutating. Fields shown as `name: type`.

**C2S (client → server commands):**

1. `SetAnchorPayload { entityId: int, anchor: BlockPos }` — set Magnetite anchor / work-zone center. Validate: owner; anchor within reasonable distance of villager; block at anchor is the Magnetite block (or allow any, design choice — **require it's the Magnetite anchor block** per spec). Updates `CaptiveData.anchor`.
2. `SetWorkRadiusPayload { entityId: int, radius: int }` — clamp `1..MAX_RADIUS` (e.g. 32). Updates radius.
3. `SetTaskPayload { entityId: int, taskType: enum(byte), config: TaskConfig }` — set worker task + options. Validate task type, sanitize config (targetBlocks must be valid block ids; minY≤maxY; toolTier 1..4).
4. `SetChestPayload { entityId: int, purpose: enum(byte){DEPOSIT,SUPPLY,PRISON_OUTPUT}, pos: BlockPos, add: bool }` — add/remove a chest of a given purpose. Validate: owner; block at pos is a `Container`/has `getContainerAt`; within radius+slack; cap list size (e.g. ≤8). 
5. `SetGuardModePayload { entityId: int, mode: enum(byte) }` — set `GuardMode`.
6. `GuardWaypointPayload { entityId: int, action: enum(byte){ADD,CLEAR,SET_LOOP}, pos: BlockPos(opt), loop: bool(opt) }` — manage patrol waypoints. Validate pos within zone+slack; cap count (≤16).
7. `SetGuardEquipmentPayload { entityId: int, slot: enum(byte), stack: ItemStack }` — **only if** equipment is handled outside menu slots. If using menu slots (recommended), this is unnecessary (slot moves handle it). Keep as optional/right-click-equip path.
8. `SetPrisonModePayload { entityId: int, mode: enum(byte) }` + reuse `SetChestPayload(PRISON_OUTPUT)` for the output chest.
9. `MarketSellPayload { marketPos: BlockPos, captiveUuid: UUID, price: int, buyer: UUID(opt) }` — sell/transfer. Server validates: seller is current owner (via key in slot or registry), price ≥0, buyer has emeralds (if buyer present/online) or it's a "list" (v2). Calls `MarketService.sellCaptive`.
10. `MarketRedeemPosterPayload { marketPos: BlockPos, slot: int }` — redeem the poster in the menu's poster slot. Server reads stack, computes tier value, consumes poster, credits emeralds.
11. `RequestJobSnapshotPayload { entityId: int }` — client asks for current full job state when opening a screen (server replies with `JobSnapshotPayload`). (Often unneeded if snapshot is sent in the menu-open data; keep for refresh.)

**S2C (server → client):**

12. `JobSnapshotPayload { entityId: int, role: enum, taskType: enum, config: TaskConfig, energy: int, status: enum, depositChests: List<BlockPos>, supplyChests: List<BlockPos>, guardMode: enum, waypoints: List<BlockPos>, patrolLoop: bool, prisonMode: enum, posterTier: int, prisonOutputPos: BlockPos(opt) }` — populate a control screen. (Sent on menu open and on `RequestJobSnapshot`.)
13. `JobStatusUpdatePayload { entityId: int, energy: int, status: enum, guardMode: enum }` — lightweight live update (for an open screen / nearby HUD). **Mostly superseded by attachment sync**; include for screen liveness if attachment sync isn't granular enough.
14. `EnterSelectionModePayload { entityId: int, purpose: enum(byte){ANCHOR,DEPOSIT,SUPPLY,PRISON_OUTPUT,GUARD_WAYPOINT} }` — instruct client to capture the next block click and reply with the appropriate C2S (`SetAnchor`/`SetChest`/`GuardWaypoint`). Lets the screen close and the player click in-world.
15. `MarketResultPayload { success: bool, messageKey: string, newBalance: int(opt) }` — feedback for sell/redeem.

**StreamCodec note:** `BlockPos` → `BlockPos.STREAM_CODEC`; `UUID` → `UUIDUtil.STREAM_CODEC`; `ItemStack` → `ItemStack.OPTIONAL_STREAM_CODEC`; enums → `ByteBufCodecs` via `idMapper`/`fromEnum` helper; lists → `BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list())`; `TaskConfig` → composite codec.

---

## 7. Milestone Build Order

Each milestone ends **compilable** and has a concrete verification. Ordered foundational → hardest, matching the prompt's request (guard patrol first, worker mining last). Assumes Core (attachment, registry, blocks, scepter, networking helpers) is already merged; if not, **M0** stubs the contract.

> Verification harness: a dev world via `./gradlew runClient` (Loom), with `/give` for the scepter/keys and `/summon villager` + capture. Where Core capture isn't ready, a **temporary dev command** `/slavemc debug ...` (registered behind a flag) sets the attachment directly for testing — **read-only-safe to design, the agent will implement it**.

**M0 — Contract stubs + module wiring (compilable skeleton).**
- Goal: project compiles with my packages; attachment `JOB` registered; enums + `VillagerJobData` codec; `JobAccess` reads/writes; empty goal classes (return false from `canUse`); `VillagerMixin` compiles and installs goals but `customServerAiStep` cancel is feature-flagged off. Stub `OwnershipService`/`MarketService` calling Core hooks (or local fallbacks).
- Files: all enums, `VillagerJobData`, `TaskConfig`, `SlaveAttachmentsExt`, `JobAccess`, `JobTuning`, empty goals, `VillagerMixin` (goal install only), `ModPayloadsAi` (register, no-op handlers), init wiring, `slavemc.mixins.json` entry.
- **Verify:** `./gradlew build` succeeds; launch client, world loads, summon a villager — vanilla behavior intact (flag off). `/data get entity @e attachment` or a debug log confirms `JOB` attaches when set.

**M1 — Guard: equip + hold/patrol (no combat).**
- Goal: convert a villager to GUARD via a temporary command/scepter; `VillagerMixin` cancels Brain for GUARD; `GuardPatrolGoal` walks between waypoints / holds; `GuardControlMenu`+`GuardControlScreen` with equipment slots + waypoint buttons + mode selector; payloads `SetGuardMode`, `GuardWaypoint`, equipment via menu slots.
- Files: `GuardPatrolGoal`, `GuardControlMenu`, `GuardControlScreen`, `MenuOpener.openGuardMenu`, `EnterSelectionModePayload`+`GuardWaypointPayload`+`SetGuardModePayload` (+ client `SelectionModeHandler`), menu type registration, `SlaveMcClient` screen reg.
- **Verify:** scepter on a captured villager opens guard menu; drag iron armor + sword in → villager renders equipped; add 2 waypoints → villager patrols between them and pauses; switch to STAY_IMMOBILE → stops; relog → equipment + waypoints persist (attachment + entity gear).

**M2 — Guard: combat (melee + targeting modes).**
- Goal: target selector goals + `GuardDefendGoal` melee; ATTACK_HOSTILES hunts monsters in zone; RETALIATE defends self + owner; STAY_IMMOBILE only hits in-reach.
- Files: `GuardHurtByTargetGoal`, `GuardOwnerHurtByTargetGoal`, `GuardNearestHostileGoal`, `GuardDefendGoal` (melee controller), `OwnershipService.isOwner/getOwner`.
- **Verify:** spawn a zombie near an ATTACK_HOSTILES guard → guard chases + kills it (within zone). Hit the owner with another player/dev → RETALIATE guard targets the attacker. STAY_IMMOBILE guard ignores distant mobs but hits adjacent ones. Confirm guard never targets its owner.

**M3 — Guard: ranged (bow + crossbow).**
- Goal: mixin implements `RangedAttackMob`+`CrossbowAttackMob`; bow/crossbow controllers in `GuardDefendGoal`.
- Files: `VillagerMixin` ranged methods, `GuardBowController`, `GuardCrossbowController`.
- **Verify:** equip guard with bow → it draws + shoots arrows at a zombie; equip crossbow → charges + fires; arrows deal damage; enchanted bow (power) increases damage.

**M4 — Prisoner: pacing + value generation + redemption item.**
- Goal: IMPRISONED villager paces in cell (`PrisonerPaceGoal`) confined; mixin tick generates potatoes OR Wanted Posters into output chest by mode; `WantedPosterItem` with tiers; `PrisonerControlScreen` to pick mode + output chest.
- Files: `PrisonerPaceGoal`, `WantedPosterItem`, `ModItemsEconomy`, `PrisonerControlMenu`/`Screen`, `SetPrisonModePayload`, prisoner tick in `VillagerMixin`, `EconomyTuning` (tier table).
- **Verify:** imprison a villager, set output chest + POTATOES → potatoes appear over time; switch to POSTERS → a tiered poster appears; leave longer → higher tier poster (lore/color reflects tier); prisoner stays in cell; relog → tier/progress persist.

**M5 — Economy: Slave Market block + bounty redemption + ownership transfer.**
- Goal: `SlaveMarketBlock`+BE; `SlaveMarketMenu`/`Screen`; redeem Wanted Posters → emeralds by tier; sell/transfer a captive (Slave Key) → `OwnershipService.transfer` updates registry + attachment owner + reissues key; emerald debit/credit.
- Files: `SlaveMarketBlock`, `SlaveMarketBlockEntity`, `ModBlocksEconomy`, `SlaveMarketMenu`, `SlaveMarketScreen`, `MarketService`, `OwnershipService.transfer`, `MarketSellPayload`, `MarketRedeemPosterPayload`, `MarketResultPayload`.
- **Verify:** place market, open it; insert a tier-3 poster + redeem → receive correct emeralds, poster consumed. Insert a Slave Key + set buyer/price → ownership moves (registry query shows new owner; old key invalid, new key valid; can't re-sell with old key). Insufficient emeralds → transaction refused with message.

**M6 — Worker foundations: anchor + energy + feeding loop + deposit (no breaking yet).**
- Goal: WORKER conversion; `WorkerControlScreen` (anchor/radius/deposit/supply/task=NONE); energy drains on a timer (placeholder "work"); `EatFromSupplyGoal` refuels from supply chest; `DepositGoal` unloads a *manually pre-filled* `slaveInventory`; `ReturnToAnchorGoal` tethers.
- Files: `WorkerControlMenu`/`Screen`, `EatFromSupplyGoal`, `DepositGoal`, `ReturnToAnchorGoal`, `ContainerAccess`, `slaveInventory` (mixin field + save/load), `JobAccess` energy, payloads `SetAnchor/SetWorkRadius/SetChest/SetTask`, HUD energy via attachment sync + `client` HUD overlay (optional).
- **Verify:** set anchor + supply chest with bread; drain energy (debug command or timer) → worker walks to supply, "eats", energy rises, returns to anchor. Pre-fill `slaveInventory` (debug) + set deposit chest → worker walks and deposits into chest (double chest works); empty supply → worker idles + STARVING status; relog → chests/anchor/energy persist.

**M7 — Worker FARM task (easiest breaking: ~0 hardness).**
- Goal: `FarmGoal` + `CropRegistry` + `MiningController` (used with tiny destroyTicks) + `WorkScanner.findMatureCrop`; harvest mature crops, capture drops to inventory, replant from seeds; integrates with deposit + energy from M6.
- Files: `FarmGoal`, `CropRegistry`, `MiningController`, `WorkScanner` (crop scan).
- **Verify:** make a wheat field in-zone, set task FARM → worker harvests mature wheat, replants, fills inventory, deposits when full, eats when hungry; energy drains per harvest; immature crops ignored; out-of-zone crops ignored.

**M8 — Worker CHOP task (vertical trunk follow + replant).**
- Goal: `ChopTreeGoal` + `SaplingRegistry`; full `MiningController` hardness model; trunk-follow upward; optional sapling replant; drop capture; stuck handling.
- Files: `ChopTreeGoal`, `SaplingRegistry`, `MiningController` (hardness/crack/sound complete), `WorkScanner.findNearestLog` + claimed-bad cooldown.
- **Verify:** plant/spawn trees in-zone, task CHOP → worker paths to a tree, breaks bottom-up with visible cracking + sounds, collects logs, replants sapling, moves to next tree; deposits logs when full; gets unstuck if a tree is unreachable; energy + feeding loop intact.

**M9 — Worker MINE task + hazard guards + perf hardening.**
- Goal: `MineGoal` with configured target blocks / ores preset; hazard avoidance (lava/void neighbors); no self-tunneling (v1 scope); `WorkScanner` 3D zone scan with cursor + caching + budget; anchor hard-clamp safety.
- Files: `MineGoal`, `WorkScanner` (3D scan + perf), hazard checks in `MiningController`, `Tags` mineable preset.
- **Verify:** expose ores in a zone (e.g. a quarry), task MINE (ores preset) → worker breaks exposed ores with correct drops (raw ore via virtual tool), ignores lava-adjacent blocks, stays in zone, deposits, eats; run with several workers/large radius → no TPS spike (profiler/`/tick` confirms scan is budgeted).

**M10 — Polish: HUD, lang (fr_fr/en_us), dashboard hook, balance pass.**
- Goal: client HUD over managed villagers (state icon + energy bar + status), full `fr_fr`+`en_us` lang for all items/blocks/menus/statuses, expose job/registry data to Core's dashboard, final `JobTuning`/`EconomyTuning` balance, sounds.
- Files: lang JSONs, `client` HUD renderer, `ModSounds` (optional), dashboard query glue (read `CaptiveRegistry` + `JobAccess`).
- **Verify:** all UI shows French strings; HUD shows energy/status; Core dashboard lists my villagers with role/status; no missing-translation keys; playtest end-to-end (capture → assign → work → deposit → sell) is smooth.

---

## 8. Risks & Recommendations

**R1 — Entity block-breaking (highest risk).**
- *Risk:* desync of crack overlay, drops lost, breaking blocks the villager can't actually reach, server lag from per-tick scans.
- *Mitigation:* deterministic `MiningController` (§2.0) with `Block.getDrops` + manual inventory insert (no item-entity littering); crack via `destroyBlockProgress(entityId, …)`; strict reach gate (REACH_SQ=9); hazard neighbor checks; hard stuck cap → return-to-anchor.
- *Fallback:* if `MiningController` proves flaky, degrade to "instant break on reach after a fixed per-block timer scaled by tier" (skip true hardness math) — still satisfies gameplay. And if pickup-to-inventory is buggy, fall back to `level.destroyBlock(pos, true, self)` (vanilla drops) + a lightweight `PickUpDropsGoal`.

**R2 — Convert-in-place + Brain suppression (architecture linchpin).**
- *Risk:* cancelling `customServerAiStep` breaks something subtle (gossip decay, raid status, baby growth, trade cooldown) or a future Villager mixin from another mod conflicts; goals starved if Brain still issues walk targets.
- *Mitigation:* cancel only for managed states; in the replacement, still tick `self.getNavigation()`-adjacent essentials handled by base `Mob.serverAiStep`; for managed villagers, also call `this.getBrain().clearMemories()`/stop active behaviors once on conversion so no stale walk-target lingers. Keep the mixin `@Inject ... cancellable` (not `@Overwrite`) for compatibility. Add `@Unique`-prefixed members to avoid clashes.
- *Fallback:* if Brain suppression is fragive, instead **clear the villager's Brain schedule + remove all sensors/behaviors** on conversion (set an empty `Brain`) rather than cancelling the tick — heavier but isolates us from `customServerAiStep` internals. Last-resort fallback to architecture **(A)** custom subclass (kept in back pocket; the Goal code is identical and reusable since it only needs a `PathfinderMob`).

**R3 — Work-zone scanning performance.**
- *Risk:* scanning a 32-radius (and 3D for mining) cube every tick for every worker = millions of `getBlockState` calls → TPS death.
- *Mitigation:* `WorkScanner` is **incremental + cached + budgeted**: (a) scan only every `SCAN_COOLDOWN` ticks (e.g. 20–40), (b) use a *cursor* that examines only `SCAN_BUDGET` positions per scan call and resumes next time, (c) cache the last-found list and a "claimed-bad" cooldown map, (d) for CHOP/FARM prefer cheap heuristics (spiral out from anchor, stop at first hit), (e) use `level.getBlockState` on already-loaded chunks only (clamp radius to loaded area). For MINE, restrict vertical range via `minY..maxY` config.
- *Fallback:* cap concurrent active scanners; if budget exceeded, the worker simply waits (status IDLE) rather than scanning harder. Optionally precompute a per-zone target list once and re-validate lazily.

**R4 — Deposit / feeding loops (oscillation + edge cases).**
- *Risk:* worker ping-pongs between work and chest; chest full / no food deadlocks; double-chest/sided inventory mishandled.
- *Mitigation:* hysteresis — `DEPOSIT_THRESHOLD` (start unload) vs unload-until-empty; `EAT_THRESHOLD` (start eating) vs eat-until-full; clear `STARVING/DEPOSIT_FULL` statuses so the owner sees deadlocks; `ContainerAccess` uses `HopperBlockEntity.getContainerAt` (correct double-chest + composter handling) and respects `WorldlyContainer` faces.
- *Fallback:* if all deposit chests full → keep mining until internal inventory full then go fully IDLE (don't drop items) and flag status; if no food → IDLE (no damage). Never delete items.

**R5 — Guard targeting correctness.**
- *Risk:* guard attacks owner or other owned guards; chases mobs across the world; ranged interface (`RangedAttackMob`) missing on Villager.
- *Mitigation:* explicit owner-exclusion in all target goals via `OwnershipService.isOwner`; clamp target search + chase to anchor radius+slack (leash); mode gating; mixin implements `RangedAttackMob`/`CrossbowAttackMob`. Don't target other villagers with the same owner.
- *Fallback:* if mixin-implemented interfaces cause issues with vanilla ranged goals, write **self-contained** bow/crossbow controllers inside `GuardDefendGoal` that don't rely on `RangedBowAttackGoal`'s `RangedAttackMob` cast (spawn arrows directly), removing the interface dependency entirely.

**R6 — Ownership transfer + Slave Key reissue (data integrity).**
- *Risk:* dupe a captive (sold but old key still works), registry/attachment divergence, selling while the villager is unloaded.
- *Mitigation:* single `OwnershipService.transfer` does registry + attachment + key reissue atomically on the server thread; key validity is checked against `CaptiveData.ownerUuid` (not just key existence) so an old key fails the owner check even if not physically destroyed; require the captive entity to be loaded (or operate by UUID via `ServerLevel.getEntity(UUID)`); refuse transfer if entity not found.
- *Fallback:* if Core doesn't expose key factory/predicate, implement a minimal key as an item with `CUSTOM_DATA{entityUuid, ownerUuid}` and validate both — but coordinate so it matches Core's key format (avoid two key types).

**R7 — Menu/selection-mode UX (clicking blocks to set positions).**
- *Risk:* awkward flow setting anchor/deposit/supply via a GUI.
- *Mitigation:* `EnterSelectionModePayload` flow — screen closes, client captures next block click (`UseBlockCallback`/attack), sends `SetChest`/`SetAnchor`; show an action-bar hint + outline. Validate server-side (must be Magnetite for anchor, must be Container for chests).
- *Fallback:* allow setting positions by **coordinates typed in the GUI** as a backup, or "set to the block I'm looking at" via a key.

**R8 — Multi-mod Villager mixin / Fabric API version drift.**
- *Risk:* `customServerAiStep` mapping name or attachment-sync API differs in the exact Fabric/Loom build.
- *Mitigation:* target the method by Mojmap signature; if absent, fall back to mixing into `Mob#serverAiStep` (which calls the Villager step) or `Villager#aiStep`. Confirm `AttachmentRegistry.Builder#syncWith` exists in the pinned Fabric API; if not, drop attachment-sync and push HUD data via `JobStatusUpdatePayload` to tracking players (`PlayerLookup.tracking(entity)`).
- *Fallback:* explicit S2C status packets to tracking players replace attachment sync entirely (already designed as packets 13/14).

---

### Critical Files for Implementation
(Absolute paths; these do not exist yet — they are the files the autonomous agent must create. Paths assume the standard Loom layout `src/main/java` and the mod base package.)

- `C:\Users\softi.DRAGON\Documents\GitHub\SlaveMC\src\main\java\fr\night\slavemc\mixin\VillagerMixin.java` — the architectural linchpin: Brain suppression, goal installation, prisoner tick, ranged-attack interfaces, internal inventory persistence.
- `C:\Users\softi.DRAGON\Documents\GitHub\SlaveMC\src\main\java\fr\night\slavemc\entity\ai\MiningController.java` — the entity block-breaking progress algorithm shared by all worker tasks.
- `C:\Users\softi.DRAGON\Documents\GitHub\SlaveMC\src\main\java\fr\night\slavemc\entity\data\VillagerJobData.java` — the per-villager attachment payload (task/energy/guard/prisoner state) + enums + codecs.
- `C:\Users\softi.DRAGON\Documents\GitHub\SlaveMC\src\main\java\fr\night\slavemc\entity\ai\WorkScanner.java` — budgeted/cached work-zone scanning (the performance-critical piece).
- `C:\Users\softi.DRAGON\Documents\GitHub\SlaveMC\src\main\java\fr\night\slavemc\economy\OwnershipService.java` — ownership transfer + Slave Key reissue integrity (the economy linchpin, consumes Core hooks).