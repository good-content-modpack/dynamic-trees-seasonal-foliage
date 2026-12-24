# Dynamic Trees & Serene Seasons: Seasonal Foliage

Experimental seasonal foliage and blossom addon for **Minecraft 1.20.1 / Forge 47.4.22**, **Dynamic Trees 1.4.10** and **Serene Seasons 9.1.0.2**.

The 2026-11-02 source batch targeted a **sacrificial survival playthrough of the modpack**, not a release-certified build. Its implementation-only and focused-unit limits were historical batch restrictions; earlier pilot evidence does not verify the newer implementation.

## Current source: natural regrowth, new worlds only

Dynamic Trees owns tree structure and native foliage. Serene Seasons supplies the calendar. The addon tracks only loaded roots and temporary work; there is no restoration ledger or persistent leaf ownership. Do not open a ticket-era save with this version. There is no migration or conversion tool. Keep those saves with their original matching client and server builds.

## Historical consolidation scope (2026-11-03)

The later Good Content consolidation authorization selects a fresh source rebuild, local candidate commits and fresh-world experimental pack activation. Existing source/unit checks and exact-artifact pack Smoke are authorized under coordinator control. Gate-controlled source publication requires every applicable gate; this is no gate waiver or permission to upload restricted pack binaries. No qualification or publication success follows from this scope update. Existing worlds and saved calendars remain protected: no old-world repair/reset, owner-native seasonal-cycle campaign, Soak, Tele Soak or visual acceptance is claimed. The subsequent natural-regrowth decision supersedes the earlier one-use restoration rules.

## New-world spring initialization

The pack now defaults new worlds to **early spring** (`starting_sub_season = 1`); existing saved calendars are not reset. Newly generated eligible DT foliage is initialized before its chunk's first client packet—not rendered leafy and stripped on a later tick. Early-spring trees start bare as their species schedule requires; mid-window generation has the due leaf fraction, summer remains leafy, and partial autumn/winter use the corresponding seasonal state. Evergreen and unchanged species remain native; tropical trees use their actual biome/local calendar.

Only unfinished generation needs a native-write receipt. The admission filter consumes it before publication. See `docs/spring-generation.md` for the historical timing argument and geometry bounds; its ledger rules are superseded. First visibility still needs verification with the full pack.

## Behaviour

- Deciduous trees physically lose their native Dynamic Trees leaves. There are no invisible leaf blocks and seasonal removal produces no leaf loot.
- When any seasonal canopy sheds, vanilla vines lose the faces attached to the removed leaves. Nature’s Spirit willow and all four wisteria colors also shed the stems and tips of their own hanging vines. This follows the leaf attachment, not a radius around the tree; independently supported vines are kept. This runs on live shedding and within the same chunk at first publication. Unknown cross-chunk supports at publication are left native. There is no retrofit sweep of already bare trees, no vine loot, and no guaranteed spring vine restoration; native vine growth remains in charge.
- A stable position-based chance follows each species’ spring and autumn windows. Living twigs can replace picked leaves; the seasonal pass never creates wood. Cut a branch to prune it.
- Seasonal growth uses native hydration and placement in empty air. Unloaded neighbors defer work. Reconciliation uses the current season, not replayed growth ticks.
- At the pack's 21-day sub-season setting, one-third of a sub-season is seven Minecraft days. Birch leaf-out starts in early spring; cherry blossoms precede its green leaf-out.
- Tropical profiles use Serene Seasons' tropical calendar in eligible biomes, rather than northern winter. Evergreen flower profiles do not shed.
- Blossom visuals are cosmetic: no extra fruit, wood or harvest products. New artwork is generated through Codex, with originals and processing provenance retained in `art/`.
- Server work defaults to 64 seasonal block mutation attempts and 2,048 candidate/topology inspections per tick. Saturation defers work rather than raising these limits.

## Catalogue

The data catalogue contains **48 profiles**: 31 temperate, four tropical dry-deciduous, eight evergreen flower profiles and five explicit unchanged controls. Optional addon entries activate only when their mods are present. Other species retain native behaviour.

Supported catalogue families include Dynamic Trees, Nature's Spirit, Fruits Delight, Quark and Dynamic Trees for Hexerei. See `catalogue-draft/inventory.json` for exact IDs. This is the standalone catalogue, not the current pack inventory. Fig has no external blossom effect. The pack overlays include Spices, Sauces & Seasoning cinnamon and clove, Hexerei mahogany flowers, Midgard trees and the remaining Overworld species. See the pack's `docs/audits/seasonal-tree-blooms.md` and `docs/assets/seasonal-trees/` for the roster and artwork provenance.

### Shared wood and natural leaves

A species-specific leaf can bloom even if several trees share the same wood. Only uniquely rooted, loaded components near the player receive shared-branch art. Missing or conflicting evidence leaves the wood native. A separate visual-only allowlist handles supported nonpersistent Goety and Upgrade Aquatic foliage. Neither path changes saved blocks or harvests.

The isolated `runVisualClient` fixture accepts `-PvisualOrchardPack=/absolute/path/to/good-content-modpack` alongside the existing fresh `-PvisualAttempt` and stopped disposable `-PvisualSeedAttempt` parameters. With this option it loads the pinned Fruits Delight dependencies, overlays the pack’s core and fruit profiles and artwork (excluding Ars-only mappings), then adds a hawberry beside spruce at full bloom. The eighth scene requires native server identity, distinct client ownership and a saved screenshot. No visual fixture code ships in the runtime JAR.

### Good Content Archwood integration

The pack supplies five extra `dtarsnouveau` profiles and their visual catalogue under `kubejs/`; these are not part of the 48 bundled profiles. Install the updated addon on both sides together with those resources. Normal foliage references the native texture. The seasonal shade and two bloom densities use nearest-neighbour reductions of the originals in `art/archwood-shades/` and `art/archwood/`.

`ArchwoodCalendar` repeats only the purple visual's bloom six sub-seasons later, centering Vexing on both equinoxes. Cascading and Vexing change shade without shedding. The server uses the same northern calendar for a separate gate on native Dynamic Trees `Pod.place` and `placeDuringWorldGen`. New Mendosteen forms at [2,4), Bombegranate [5,6.67), Flashpine [6,8), Frostaya [10,12), Bastion [2,3) and [8,9). These are opportunities, not guaranteed harvests. The gate does not alter existing pods, inventories or native maturation. Without a calendar, placement remains native.

Before shared-world use, compare planted and naturally generated stands through all 12 sub-seasons, including first chunk visibility, restart, two-client rendering, spring recovery, and pod maturation and harvest across each boundary. Check access to pod-dependent glyphs, threads and the Forestation ritual in the final recipe set. See also `scripts/test_archwood_seasons.py` in the pack for static resource checks.

## Historical source-batch artifact notes

Use the existing Java 17 SDK:

```sh
JAVA_HOME="$HOME/.sdkman/candidates/java/17.0.17-tem" \
TMPDIR="$HOME/.tmp" ./gradlew assemble
```

The earlier, pre-spring-initialization runtime artifact is `build/libs/dynamic-trees-and-serene-seasons-seasonal-foliage-0.1.0.jar` (236,740 bytes; SHA256 `a5cd5118ace48fb18f983441ecf985c827c0553e0fcc302bbd678942202b8809`). It is historical evidence, not the fresh consolidation artifact. Compilation/assembly is not gameplay verification. The earlier batch allowed only isolated unit tests and necessary compilation; the later consolidation additionally requires its authorized exact-artifact pack Smoke. Owner-native, Forge GameTest, seasonal-cycle and visual campaigns remain outside that authorization.

The mod is intended for both client and server. Keep their versions matched. This repository does not automatically deploy the artifact into the modpack.

## Operator controls

Permission level 2:

- `/seasonaltrees validate` — report active species and native leaf-reference validation.
- `/seasonaltrees inspect <root position>` — inspect loaded-root tracking and queue depths.
- `/seasonaltrees reconcile <root position>` — enqueue one loaded root; no broad scan or chunk forcing.

Profiles live under `data/<namespace>/seasonal_trees/`; visual definitions live under `assets/seasonal_foliage/seasonal_visuals/catalogue.json`. Reload publication is atomic. Profile changes trigger reconciliation. Clients use native block identity, synced profiles and calendar time for cosmetic rendering; species sharing a block cannot always be distinguished.

## Playtest safety and limitations

Use a **new disposable world**, not an established save. Save/load, long-season behaviour, broad mod interactions and performance still need real playtesting. Large-world save and runtime costs, multiplayer and client rendering still require qualification.

**Do not simply delete the JAR to reverse winter defoliation.** Removing the code cannot restore unloaded trees' missing leaves. For rollback, restore a backup together with its matching modpack.

Existing test failures and the precise scope of prior successes remain recorded in `docs/qualification-status.md`. Deferred validation must not be reported as passing. The earlier implementation batch did not modify existing player worlds or distribute a pack; the selected consolidation candidate remains subject to its fresh rebuild, Smoke and publication gates.
