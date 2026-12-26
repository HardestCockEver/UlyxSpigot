# UlyxSpigot

Minecraft Java 1.21.11 server fork based on Paper build 133 (55000b168182ade302b22cdcd118e8d11547fb89).

The UlyxSpigot version stays fixed at [`0.1.0`](VERSION). Use the Git commit to identify individual builds.

The bootstrap, Bukkit version, `--version` and `/version` report the fork version. `tools-sv/BrandOutput.java` updates the inner manifest and selected display strings when packaging. Upstream build metadata, compatibility identifiers, plugin namespaces and saved data keys are retained. The version command points to this repository instead of comparing fork builds to upstream releases.

## Build from a clean clone

Linux: install a full JDK 21, Python 3.10+, curl and GNU patch. Run `python3 build.py`. The first build downloads pinned inputs and verifies SHA-256. Output: `UlyxSpigot-0.1.0.jar`. No original Ulyx server or UniverseSpigot JAR is required.

The build reconstructs the official Paper server, runs Vineflower 1.11.2 on the affected classes and applies per-file unified diffs from `paper-server/patches/sources`. Inspect generated sources in `work/generated`. Edit patches or regenerate them from `work/base-paper` and `work/base-extra`; changes made only in the generated tree are overwritten. Fork Java lives in `paper-server/src/main/java` and `paper-api/src/main/java`. The build compiles the files in `tools-sv/sources.txt` and the map API changes, keeping unmodified classes from the pinned Paper release. This is a custom patch build, not Gradle paperweight.

## Run and tune

See [the UniverseSpigot comparison and port status](UNIVERSE.md) and [world tick ownership notes](WORLD-TICKING.md). Asynchronous tracking and mob counting are experimental snapshot calculations. Use a restart when changing worker options. `behavior.disableBlockTicking`, `disableFluidTicking` and `disableBlockEvents` can stall farms and accumulate queued work. Leave them off for survival.

Run the built JAR in a dedicated directory with `java --add-modules jdk.incubator.vector -jar UlyxSpigot-0.1.0.jar --nogui`. Follow the Minecraft EULA instructions on first launch. See [defaults](paper-server/src/main/resources/configurations/ulyxspigot.yml). Back up existing configurations and worlds when migrating. Legacy settings are reported in the server log; the template is version 2.

### Metrics (bStats)

UlyxSpigot registers anonymous [bStats](https://bstats.org) metrics as service `36282` so usage can be counted in aggregate. Data is sent every 30 minutes from a background daemon thread — never from the tick thread — and contains only platform fields (player count, online mode, versions, Java/OS, core count) plus the fixed fork version. Opt out with `metrics.enabled: false` in `ulyxspigot/ulyxspigot.yml`; the global `enabled: false` in `plugins/bStats/config.yml` is also respected. Setting `-Dulyxspigot.metrics.test=true` disables metrics entirely (used by the test suite so tests never touch the network). The embedded bStats library is the official `bstats-base` 3.2.1 under the MIT license in [`licenses/BSTATS-LICENSE.txt`](licenses/BSTATS-LICENSE.txt).

### GitHub Actions, releases and KingHost

Pushes to `main`, all pull requests and manual `workflow_dispatch` runs build and test on GitHub-hosted Ubuntu runners (`.github/workflows/ci.yml`) and upload `UlyxSpigot-0.1.0.jar`, its `.sha256` and `build-info.txt` as an artifact. Pushes to `main` (or a manual dispatch from `main`) also trigger `.github/workflows/release.yml` to publish a GitHub Release tagged `ulyxspigot-0.1.0-<shortcommit>` with the fixed asset name `UlyxSpigot-0.1.0.jar`; existing releases (including `universespigot-1.21.11-hmm`) are never overwritten, and reruns only upload any missing asset without `--clobber`.

The manual KingHost workflow (`.github/workflows/kinghost-test.yml`, secrets `KINGHOST_API_TOKEN` and `KINGHOST_SERVER_ID`) defaults to a read-only `dry_run`. A `deploy_test` run requires the server to be offline first, replaces `server.jar` (the new JAR stays in place; there is no backup/restore), starts the server once in an isolated temporary world (`ulyxci-<run-id>`), verifies the `Done` log line, stops the server, deletes only that temporary world (`<world>`, `_nether`, `_the_end`), restores the original `level-name` in `server.properties` from an in-memory snapshot and leaves the panel server offline; original plugins, configs and worlds are not moved. A manual `stop` action stops the panel server to `offline` without building or touching files.

Additional verification workflows run on topic/integration branches or manual dispatch (never automatically on pushes to `main`):
* `.github/workflows/bootstrap-evidence.yml`: captures cold/warm startup, CLI `--version`/`--help`, EULA first-start, console and in-game `/version`, TCP status ping, `minecraft:brand`, port-bind failure logs and static bytecode brand scans.
* `.github/workflows/antixray-check.yml`: runs ABBA microbenchmarks against stock Paper, bit-for-bit chunk packet equivalence checks and a disposable live TCP wire probe.
* `.github/workflows/mineflayer-stress.yml`: runs a 50-bot Mineflayer 1.21.11 physics, heavy redstone/hopper/furnace farm, radial chunk-loading and Anti-Xray stress suite locally on the runner (or in an isolated temporary world on KingHost when explicitly targeted, restoring configurations and leaving the server offline).

### Movement checks

`settings.moved-wrongly-threshold` and `settings.moved-too-quickly-multiplier` in `spigot.yml` default to `Double.MAX_VALUE` (`1.7976931348623157E308`), applied once with `ulyxspigot-migrations.*` markers so values customized by an administrator are never overwritten on reload or restart. Movement enforcement is delegated to dedicated packet-level anticheats such as GrimAC (avoiding uncompensated double-setbacks while keeping `NaN`/`Infinity`, coordinate clamp, unloaded-chunk and `CLIPPED_INTO_BLOCK` checks intact, with right-associative `(i * speed)` evaluation preventing `0.0 * Infinity` `NaN` edge cases). Administrators can lower them back to `0.0625` and `10.0` in `spigot.yml` at any time.

### Anti-Xray

Paper's built-in Anti-Xray engine (`ChunkPacketBlockControllerAntiXray`, `BitStorageReader`, `BitStorageWriter`) is optimized with bit-identical packet output and RNG call parity (`3.56x–5.10x` faster in `HIDE`, `1.81x–2.30x` in `OBFUSCATE` / `OBFUSCATE_LAYER`, and `0 B` heap allocation inside `obfuscate`). The compiled `anticheat.anti-xray` preset in `config/paper-world-defaults.yml` is tuned for Minecraft 1.21.11 (`32` `hidden-blocks` covering both Overworld and Nether ores/containers, `12` `replacement-blocks` eliminating Tuff, Granite, Geode and Netherrack ore-vein silhouettes, still `enabled: false` by default; existing servers that already have `paper-world-defaults.yml` are not overwritten, so administrators can copy the updated block lists manually).

Three opt-in extensions are available in `ulyxspigot/ulyxspigot.yml` (all `enabled: false` by default):
* `anti-xray.block-entities`: strips 6-face solid-enclosed `BlockEntity` entries from chunk packets and overflow `extraPackets` to block ChestESP/StorageESP, revealing them in strict packet order (`BlockState` update before `BlockEntityData`) when an adjacent solid block changes.
* `anti-xray.line-of-sight`: hides cave-exposed ores outside player line of sight using a Folia-safe 3D DDA raycaster over immutable primitive snapshots, failing open with a 20-tick cooldown if `max-micros-per-tick` is exceeded.
* `anti-xray.mining-alerts`: tracks sliding-window buried-vein mining ratios to alert staff with clickable teleport components, paired with `/ulyx antixray [status|inspect|reset]`.

### Core `performance` options

* `performance.map-palette-deduplication`: optional bounded per-image dictionary for plugin map images. Transparent pixels use index zero. A noisy image or large palette falls back to the normal matcher. Off by default. Paper cache integrations take precedence.
* `performance.ticking.world.staggerItemMergeSearch`: spread merge scans by entity ID. The moving and stationary intervals default to 2 and 40 ticks.
* `performance.hoppers.throttleFullTargetContainer`: positive cooldown in ticks, disabled at -1. Test with redstone farms before enabling.
* `performance.hoppers.idle-backoff.enabled`: backs off empty hopper probes up to `max-ticks` (8 by default), with live input checks and regular transfer cooldowns. Disabled by default.
* `performance.idle-furnace-backoff.enabled`: exponential tick backoff up to `max-ticks` (`40` by default) for idle or stalled `Furnace`, `BlastFurnace` and `Smoker` block entities with 12 `0-tick` wake gates (`3.8x–4.0x` faster and `96.7%` less heap allocation on stalled furnaces). Disabled by default.
* `performance.dirty-inventory-tracking`: avoids work on unchanged empty slots while still checking the client's slot state. Disabled by default.
* `performance.player-autosave-budget.enabled`: limits periodic player snapshots by time (`microseconds`, default 1500) and Paper's per-tick save cap. It always allows the first due save and leaves explicit saves and shutdown saves outside the budget. Disabled by default.
* `performance.collect-world-mspt`: collect timing data without parallel world mutation. Visibility events, live pathfinding and mob creation run on the owning thread. `asynchronous.data-saving.enabled` moves player snapshot compression and writes to ordered workers.
* Scheduler changes require restart. Tick intervals larger than 1 change simulation timing. World save suppression can increase memory usage and discard progress. Keep it off for persistent worlds.

### Adaptive options

These `performance` options default to off. Enable separately in `ulyxspigot/ulyxspigot.yml` and restart. Measure with real players before tuning.

* `adaptive-entity-tracking`: for eligible adult animals with up to eight viewers, check movement every second normal interval beyond 32 blocks, or every third interval beyond 48 blocks at very low speed. The closest viewer determines the shared cadence. Forced sync and dirty metadata bypass it.
* `adaptive-mob-ai`: when no alive player is within 24 blocks, eligible slow adult animals search for goals every four ticks at 45–49.99 average MSPT and every eight ticks at 50+ MSPT. Running goals still use the normal lightweight tick, and navigation continues.
* `chunk-send-budget.enabled`: apply a soft per-player limit of `chunk-send-budget.microseconds` (1000 by default). Start at most 2, 4 or 8 sends per pass for queues of <16, 16–63 or 64+ chunks, subject to Paper's rate limiter. The first eligible send can exceed the time budget. Deferred chunks remain queued.
* `redundant-metadata-suppression`: skip consecutive identical single-field packets for base flags, custom-name visibility, silence or gravity on the same connection in the same tick. Packets with completion listeners, bundles and off-thread sends bypass the filter. Leave off with plugins rewriting outgoing packets.

## Checks

See [the performance settings audit](PERFORMANCE.md) for scope and conditions. `PerformanceConfigRegression` changes and restores each bundled `performance` option in a temporary directory and verifies the JVM configuration state. That check covers configuration loading; gameplay effects and estimated savings require separate testing.

The following `performance` switches are independent. `particle-broadcast.early-cull` checks the world and squared distance before Bukkit visibility, and creates the broadcast packet only for a valid recipient. `particle-broadcast.limit-ambient` is opt-in: the default `ambient-radius` of 24 applies to selected smoke, ash, leaves and spores. Forced particles, always-visible particles and targeted sends retain their original range.

`fast-packet-filters` checks packet types before looking up sound and particle options. `item-merge-prefilter` avoids wall raycasts for incompatible item stacks when Paper's wall protection is on and the merge budget is unlimited. `skip-exhausted-merge-scans` avoids neighbour queries after the configured per-world merge budget is spent. With the default unlimited budget the latter does not impose a cap.

Run `python3 test.py` after building. It runs 21 regression suites (including `ConfigUsageAudit` across all 236 shipped `ulyxspigot.yml` keys and 227 active `UlyxConfig` fields, `PerformanceConfigRegression` across 73 `performance` keys, wire-level chunk/Anti-Xray/BlockEntity/line-of-sight checks, movement defaults, furnace and hopper backoff, redstone/teleport bug fixes, ordered save jobs, item scheduling, real scheduled tick queues, map output against scalar results and `MetricsRegression`). Palette timings measure 128x128 synthetic images, not overall TPS. JVM verification and named-class symbol checks run during the build. Test your plugins, backups and workload separately before deploying.

Run `python3 tools-sv/integration/test_transfers.py /path/to/eula.txt` with PyYAML and an accepted Minecraft EULA to check hopper transfers and item conservation across a restart on temporary localhost worlds, with all seven switches off and on. When running as root, set `PROBE_USER` to an unprivileged account.

## Upstream

Based on [Paper](https://github.com/PaperMC/Paper), including Bukkit, CraftBukkit, Spigot and Moonrise. Includes recovered UlyxSpigot and Pufferfish-derived changes. See [licensing](LICENSE.md) and [where each part of this tree came from](PROVENANCE.md). Minecraft and the upstream server binaries are not included.
