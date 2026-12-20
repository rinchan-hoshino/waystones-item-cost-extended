# Changelog

## 2.1.9

- **1.20.1 Scroll & Same-Waystone Custom Item Cost Fix (Issue #4)**:
  - Added configurable `[legacy_1_20_1].exemptWarpModes` in `waystones-item-cost-extended.toml` (default: `["WARP_SCROLL", "RETURN_SCROLL", "BOUND_SCROLL", "CUSTOM"]`, case-insensitive; set to `[]` to charge scrolls as well), matching upstream Waystones `14.1.x` where scroll and custom warps have `0.0` XP cost multiplier.
  - Skipped custom item costs on same-waystone teleports (`fromWaystone == targetWaystone`).
  - Unified server-side `LegacyTeleportHandler` and client-side `LegacyWaystoneButtonMixin` (reading `WaystoneSelectionMenu#getWarpMode` and `#getWaystoneFrom`) via `LegacyTeleportRules` so exempt warp modes and same-waystone entries hide both item cost icons/counts and item cost tooltips.

## 2.1.8

- **1.20.1 Waystone Button Dual-Cost UI Overlap Fix (Issue #4)**: Moved the custom item cost icon and count on `1.20.1` `WaystoneButton` from the right side (where it overlapped Waystones' distance text) to the left side after any XP level orb/`+` indicator (matching Waystones `1.21.1` / `26.x` `CombinedRequirementRenderer`). Extracted pure layout math into `LegacyWaystoneButtonLayout` with automatic compact overlay fallback for long button names or narrow buttons, and deferred the item hover tooltip while hovering Waystones' native XP icon zone (`mouseX <= x + 16`).
- **Minecraft 26.4.1 Support**: Updated the `26.4` targets to `26.4.1` (`26.4.1-fabric` with Fabric API `0.170.0+26.4.1`, `26.4.1-neoforge` with NeoForge `26.4.1.3-beta`, against upstream `Waystones 26.4.0.1`, `Balm 26.4.0.3`, and `Shogi 26.4.0.2`).

## 2.1.7

- Eliminated multi-minute server login stalls on large modpacks by keying the crafting denomination cache on `RecipeManager` (with automatic invalidation on `/reload`) instead of ephemeral `RecipeManager#getRecipes()` collection views.
- Added zero-allocation `plain(ItemStack)` fast paths (`getComponentsPatch().isEmpty()` on 1.21.1/26.x, `!hasTag()` on 1.20.1) and direct single-item `Ingredient` inspection (`ItemValue` / single-entry `TagValue` size check on 1.21.1 NeoForge, streaming `Holder<Item>` check on 26.x) with immediate short-circuiting so large item tags are never expanded during denomination scanning.

## 2.1.6

- **Minecraft 26.4 Support**: Added `26.4` (Fabric & NeoForge) targets against upstream `Waystones 26.4.0.1`, `Balm 26.4.0.3`, and `Shogi 26.4.0.2`, expanding the release matrix to 12 targets (`1.20.1`, `1.21.1`, `26.1.2`, `26.2`, `26.3`, `26.4` across Fabric & Forge/NeoForge).
- **Minecraft 26.4 Config Screen Adapter**: Introduced a minimal `VersionedScreen` base (`adapters/26-screen-v26_1` vs `adapters/26-screen-v26_4`) to bridge Minecraft `26.4`'s single-argument `Screen.extractRenderState(GuiGraphicsExtractor)` cleanly without duplicating `WaystonesItemCostConfigScreen`.
- **Mixin Refmap Closure Fix & Permanent Guardrail**: Explicitly declared `"refmap": "waystones_item_cost_extended.refmap.json"` in obfuscated (`1.20.1` Forge/Fabric & `1.21.1` Fabric) Mixin configs and added permanent bidirectional refmap closure enforcement in both `ArchitectureContractTest` and `scripts/build-matrix.py`.
- **Toolchain & Version-Tuple Refactor**: Upgraded to `Gradle 9.9.4`, `fabric-loom 1.20.1`, `ModDevGradle 2.0.150` (`neoforge` + `legacyforge`), unified all 6 Fabric targets under `fabric/`, and replaced hardcoded MC version checks with generic `(major, minor)` tuple comparisons (`mcAtLeast` / `parse_mc_version`).
- **Documentation**: Added a distance-scaled Shogi emerald cost example (`item_cost('minecraft:emerald', 1 + floor($distance * 0.001))`) to `README.md`.

## 2.1.5

- **Waystones Warp Menu FPS Drop Fix (Large Modpacks)**:
  - **O(1) Weak-Identity Recipe Graph & Denomination Cache (`CraftingDenominations`)**: Cached the reversible crafting graph and resolved denomination maps per immutable recipe snapshot using weak-identity keys (`ReferenceQueue`-cleaned `ConcurrentHashMap` + volatile fast path), eliminating repeated full-table `HashSet`/graph rebuilds and `BigInteger` BFS on every frame in 5,000+ recipe modpacks with zero memory leak on `/reload`.
  - **Client-Only Per-Tick UI Preview Cache (`ClientPaymentPreviewCache` / `TickPreviewCache`)**: Cached client-side `canAfford` and hover tooltip preview calculations per `(player, tickCount, inventoryFingerprint, recipesIdentity)` across `1.20.1` (`legacy`), `1.21.1` (`requirement`), and `26.x` (`shogi`), reusing a single per-tick Shulker Box / Bundle decode and skipping unused `before` and `insertAttempt` full-inventory deep copies. Server-side `consume` / `rollback` / `commit` paths remain 100% live and uncached.

## 2.1.4

- **Multi-Chunk Airship Cold-Start Wakeup (`1.21.1` & `26.x`)**: Extended `SableHeaderStreamVisitor` to stream top-level `uuid` and `world_bounds` (`minX..maxZ`) without allocating `plot.chunks`, and added full-bounding-box `BLOCK_TICKING` chunk tickets (`worldChunkBounds()` + `.slvlr` `holdingChunk`) during `WaystoneTeleportEvent.Prepare` so large multi-chunk airships wake reliably from cold storage.
- **Sable Cold-Start `HoldingChunkMap` Rehydration Fix**: Updated `PhysicsModBridge` to rehydrate unloaded `SubLevel`s from disk (`*.slvlr` / `*.slvls`) and trigger `ServerChunkCache` distance-manager updates even when `allHoldingSubLevels` is empty after a server restart.
- **Config Screen Button Width**: Widened `WaystonesItemCostConfigScreen` option buttons (`Math.min(290, Math.max(240, this.width - 40))`) across `1.20.1`, `1.21.1`, and `26.x` so long English labels fit without overflow.

## 2.1.3

- **Balm 21.0.67 NeoForge `ServerTickEvent` Fix**: Replaced `Balm.getEvents().onTickEvent(TickType.Server, ...)` (which registers the abstract `ServerTickEvent` class on Balm 21.0.67 / NeoForge 1.21.1 and throws `IllegalArgumentException`) with loader-native server tick hooks (`NeoForge.EVENT_BUS` `ServerTickEvent.Post`, Fabric `ServerTickEvents.END_SERVER_TICK`, Forge `TickEvent.ServerTickEvent`) and isolated every registration in `NetworkingMixin` and `PhysicsPosSync` with independent `MixinGuard` guards.
- **Sable Cold-Start Offline Airship Resolution & Wakeup**: Added zero-warmup offline resolution for unloaded Sable SubLevels (`SubLevelContainer` occupancy check + in-memory `SubLevelHoldingChunkMap` inspection + read-only `world/sublevels/*.slvls` NBT scanner with negative-result TTL caching). Even after a fresh server restart with an empty `PhysicsPosStorage` cache, opening a Waystone menu displays the real airship distance (never `0m`) and clicking teleport resolves the holding chunk, wakes the unloaded airship SubLevel, and completes the teleport cleanly.

## 2.1.2

- **Sable 2.0.x Compatibility Fix**: Fixed `PhysicsModBridge` method-handle resolution against Sable 2.0.x's `ActiveSableCompanion` (`getContaining(Level, Vec3i)` / `(Level, Position)`) and `dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(Level)` so airship/contraption Waystones accurately project to real-world coordinates in both client tooltips and server payments.
- **Unloaded Airship Sub-Level Wakeup on Teleport (`1.21.1`)**: Added automatic world-chunk ticket loading and Sable `SubLevelHoldingChunkMap` wakeup in `WaystoneTeleportEvent.Prepare` so teleporting to an airship Waystone whose chunk has been unloaded for a long time reliably wakes the sub-level instead of failing with a missing-waystone error.
- **Continuous Position Sync & Lock-Free Client Cache**: Added periodic server-side position refresh for active physics-space Waystones so moving airships keep their cached world coordinates fresh before unloading, and made client S2C cache updates atomic.

## 2.1.1

- **Minecraft 26.3 Support**: Added `26.3` (Fabric & NeoForge) targets using the `shogi` generation layer, expanding the release matrix to 10 targets.
- **1.20.1 Forge `pack.mcmeta` Fix (Issue #3)**: Included a valid `pack.mcmeta` (`pack_format: 15`) in the `1.20.1` Forge JAR root so Forge 47 loads mod resources cleanly without `failed to load a valid ResourcePackInfo` warnings.

## 2.1.0

### Physics Sub-World Waystone Distance Support (Sable / Create: Aeronautics / Simurail & Valkyrien Skies 2)
- **Zero-Dependency Physics Coordinate Resolver (`PhysicsPosResolver`)**: Automatically projects Waystone and player coordinates out of physics sub-worlds (`Sable` used by Create: Aeronautics / Simurail, and `Valkyrien Skies 2`) via lazy `MethodHandle` reflection — zero external hard dependencies and zero overhead when no physics mod is installed.
- **Unloaded Ship `SavedData` Cache**: Persists last-known real-world coordinates for physics-space Waystones on the server so unloaded airships/trains still charge realistic real-world distances instead of ~28,960 km Plot/Shipyard fees.
- **Out-of-View Client S2C Sync (`PhysicsPosSync`)**: Syncs compact physics Waystone world coordinates on login and before opening the Waystone selection menu, keeping client GUI distance labels, sorting, tooltips, and button states 100% consistent with server costs even outside tracking range.
- **Safety Valve & Config Toggle**: Added `fixPhysicsShipDistance = true` in `waystones-item-cost-extended.toml` and in-game Config Screen (`en_us` / `zh_cn` / `zh_tw` / `ja_jp`). Uncached Plot/Shipyard Waystones gracefully fall back to 0 distance (base fee) rather than locking buttons with astronomical costs.
- **Full 8-Target Coverage & Verification**: Covered all distance entrypoints across `1.20.1`, `1.21.1`, `26.1.2`, and `26.2` (Fabric/Forge/NeoForge), backed by 1,500-round physics property invariant tests and a packaged-JAR NeoForge `1.21.1` GameTest E2E scenario.

## 2.0.1

- **Dedicated Server isolation**: Separated client-only initialization (`WaystonesItemCostForgeMod$ClientInit` and `WaystonesItemCostNeoForgeMod$ClientInit`) into dedicated client classes so dedicated servers never load client GUI or screen classes.
- **Verification**: Validated across the 8-target build matrix, unit/property tests, packaged-JAR architecture contracts, and real Minecraft 1.21.1 NeoForge GameTest E2E.

## 2.0.0

### Core Architecture & Platform Support
- Standardized Mod ID `waystones_item_cost_extended` and unified Java package `dev.rinchan.waystonesitemcost`.
- Standardized Mixin configs to `waystones_item_cost_extended.mixins.json` and `waystones_item_cost_extended.client.mixins.json` with soft-degradation logging (`MixinGuard`) so unexpected Waystones/Shogi internal changes safely fall back to vanilla behavior instead of crashing.
- Converged build matrix to 8 mainstream targets: `1.20.1` (Fabric/Forge), `1.21.1` (Fabric/NeoForge), `26.1.2` (Fabric/NeoForge), and `26.2` (Fabric/NeoForge) with zero external library dependencies.

### New Features
- **Zero-Dependency TOML Config**: Configuration via `config/waystones-item-cost-extended.toml` with hot-save support.
- **Sensible Defaults**: Enabled `recipePayments = true`, `searchNestedContainers = true`, and `showPaymentPreviewTooltip = true` by default.
- **Nested Container Deductions**: Deduct payment items from Bundles and Shulker Boxes inside inventory while strictly keeping returned change in ordinary inventory slots `0..35`.
- **UI Payment Preview & Full-Inventory Diagnostics**: Added localized tooltip breakdown lines (actual payment, change returned, wallet usage, nested container usage) and explicit red warnings (`INVENTORY_FULL_FOR_CHANGE`) displaying the exact number of slots to free both in tooltips and on teleport rejection.
- **Native Config Screen**: Added in-game Config Screen (Mod Menu on Fabric with compile-only stub, native config factory on Forge/NeoForge) featuring a Waystones item cost rule status bar and a one-click **"Copy Emerald Cost Config Example"** button.
- **Minecraft 1.20.1 Support**: Added `[legacy_1_20_1]` custom item cost rules (base, per-km, cross-dimension, optional vanilla XP waiver) powered by `WaystoneTeleportEvent.Pre` and `WaystoneButton` rendering, sharing the exact same payment engine.
- **Minecraft 26.x Recipe Sync**: Added Server → Client reversible crafting denomination sync for `26.1.2` and `26.2` so client previews match server datapacks.
- **Expanded Lightman's Currency Support**: Added optional native integration for `1.20.1` (Forge) and `26.1.2` (NeoForge) alongside `1.21.1` (NeoForge).
- **4-Language Localization & New Icon**: Added `en_us`, `zh_cn`, `zh_tw`, and `ja_jp` translations and a new original 64×64 pixel-art badge icon (exported at 512×512).

## 1.2.0
- Added optional native Lightman's Currency integration for NeoForge 1.21.1.

## 1.1.1
- Fixed recipe lookup cost in Waystones menu.

## 1.1.0
- Extended Waystones item payments with shared reversible crafting denominations.
