# UlyxSpigot (`ver/26.2`)

Single-version Minecraft Java `26.2` server fork based on **Purpur** (MIT License, [`PurpurMC/Purpur@ver/26.2`](https://github.com/PurpurMC/Purpur/tree/ver/26.2)):

| Field | Value |
| --- | --- |
| Branch | **`ver/26.2`** ([sibling `ver/1.21.11`](https://github.com/HardestCockEver/UlyxSpigot/tree/ver/1.21.11) · [navigation `main`](https://github.com/HardestCockEver/UlyxSpigot/tree/main)) |
| Minecraft / Protocol | `26.2` (protocol `776`) |
| Upstream Purpur | `#2633` (MIT) · commit `3f5d9c0e80b56812c1694e014d44fabf540a4cad` |
| Underlying Paper base | `#135` (`STABLE`) · commit `e4d6dfd1597968e78a3d405dce73d1d1f14a4b81` |
| Java | JDK `25` |
| Output JAR | `UlyxSpigot-26.2-0.1.0.jar` |
| Release tag format | `ulyxspigot-26.2-0.1.0-<shortsha>` (3 assets: JAR, `.sha256`, `build-info.txt`) |

The UlyxSpigot version stays fixed at [`0.1.0`](VERSION). Use the Git commit (and release tag) to identify individual builds.

The bootstrap, Bukkit version, `--version`, and `/version` report the fork version. `tools-sv/BrandOutput.java` updates the inner manifest and selected display strings when packaging. `src/main/java/org/purpurmc/purpur/PurpurVersionFetcher.java` retains Purpur's `VersionFetcher` contract while returning `distance() == -2` and pointing update checks to this repository instead of upstream Purpur builds. Upstream compatibility identifiers, plugin namespaces, and saved data keys are retained.

## Branch & single-version layout

UlyxSpigot uses a PurpurMC-style per-version branch layout. This branch (`ver/26.2`) contains only `26.2` directly at the repository root:

- `version.json`: pinned Purpur `#2633` metadata (commit, API v2 URL, SHA-256, MD5, extracted server JAR hash, JDK `25`, Vineflower `1.12.0`).
- `lists/`: `paper.list` (`123` entries), `extra.list` (`5` entries), and `sources.txt` (`169` server sources; omits unpatched `CraftItemStack`).
- `patches/sources/`: `122` per-file unified diffs applied with `--fuzz=0`.
- `src/`: `42` Java files (`41` custom UlyxSpigot server files + `src/main/java/org/purpurmc/purpur/PurpurVersionFetcher.java`) and `src/main/resources/configurations/{ulyxspigot.yml, pufferfish.yml}`.
- `api-src/`: `5` SIMD/map API override files.
- `test-src/`: `13` version-specific regression test overrides for `26.2`.
- `tools-sv/`: build, packaging, branding, verification, regression test suites, integration probes, and benchmark helpers.
- `build.py` / `source-build.py` / `test.py` / `update-purpur.py`: cross-platform single-version CLI entry points.
- Zero `.jar` files are tracked in Git (see [PROVENANCE.md](PROVENANCE.md)).

Other branches: [`ver/1.21.11`](https://github.com/HardestCockEver/UlyxSpigot/tree/ver/1.21.11) (MC `1.21.11`, Purpur `#2568`, JDK `21`) and [`main`](https://github.com/HardestCockEver/UlyxSpigot/tree/main) (navigation hub, shared docs, roadmap, and audits).

## Build from a clean clone

Install Python 3.10+, `curl`, GNU `patch`, and JDK `25`:

```bash
git clone -b ver/26.2 https://github.com/HardestCockEver/UlyxSpigot.git
cd UlyxSpigot
python3 build.py   # outputs UlyxSpigot-26.2-0.1.0.jar
```

Pass `--java-home <path>` to override JDK auto-discovery (`tools-sv/jdk_util.py` checks `ULYX_JAVA_25_HOME`, `JAVA_HOME_25_X64`, `JAVA_HOME`, and standard install paths). The first build downloads pinned Purpur `#2633`, Vineflower `1.12.0`, and Maven dependencies and verifies SHA-256 hashes.

The build extracts the official Purpur server inside `work/26.2/`, decompiles affected classes with Vineflower `1.12.0`, applies `patches/sources/*.patch` with `--fuzz=0`, compiles `lists/sources.txt` + `api-src/`, verifies API symbols and JVM bytecode (`-Xverify:all`), embeds `bstats-base` `3.2.1` + MIT license, and packages `UlyxSpigot-26.2-0.1.0.jar`. Edit patches or regenerate them from `work/26.2/base-paper` and `work/26.2/base-extra`; changes made only inside `work/26.2/generated/` are overwritten.

## Updating Purpur builds (`update-purpur.py`)

Purpur updates are queried from the Purpur API v2 (`https://api.purpurmc.org/v2/purpur/26.2/...`):

```bash
python3 update-purpur.py --check      # check pinned Purpur build against latest 26.2 build
python3 update-purpur.py --discover   # list available Purpur Minecraft versions
python3 update-purpur.py --apply      # update version.json to the latest 26.2 build
```

## Run and configuration

Run the built JAR in a dedicated directory with JDK 25+:

```bash
java --add-modules jdk.incubator.vector -jar UlyxSpigot-26.2-0.1.0.jar --nogui
```

Follow the Minecraft EULA instructions on first launch and back up existing configs and worlds when migrating.

### `purpur.yml` and coexisting configs

Because UlyxSpigot is rebased on Purpur `#2633`, **`purpur.yml`** is generated at the main server root with full Purpur global and per-world configuration (`PurpurConfig` `config-version: 49` and `PurpurWorldConfig`):

- `settings.server-mod-name` defaults to `ServerBuildInfo.buildInfo().brandName()`, which reports **`UlyxSpigot`**.
- Purpur commands are registered as usual (including `/purpur` and Purpur's `/tpsbar`, plus `/rambar`, `/ping`, `/ram`, `/uptime`, `/compass`, `/credits`, and `/demo`).
- `purpur.yml` coexists cleanly with:
  - `ulyxspigot/ulyxspigot.yml` (defaults packaged from [`src/main/resources/configurations/ulyxspigot.yml`](src/main/resources/configurations/ulyxspigot.yml))
  - `pufferfish.yml` (defaults packaged from [`src/main/resources/configurations/pufferfish.yml`](src/main/resources/configurations/pufferfish.yml))
  - `spigot.yml` (S20 movement defaults `Double.MAX_VALUE`, preserves `config-version: 13`)
  - `config/paper-world-defaults.yml` (Anti-Xray preset, `enabled: false` by default)

### Features & defaults

See [UNIVERSE.md](UNIVERSE.md), [PERFORMANCE.md](PERFORMANCE.md), and [WORLD-TICKING.md](WORLD-TICKING.md). Asynchronous tracking, mob counting, and experimental parallel world ticking default to **off**. Restart the server when changing worker or thread settings. Leave `behavior.disableBlockTicking`, `disableFluidTicking`, and `disableBlockEvents` off for survival.

- **Parallel World Ticking (`experimental.parallel-world-ticking`):** Opt-in Dynamic Per-Tick World Lease ticker (`UlyxParallelWorldTicker`, `UlyxWorldTickThread`, `CrossWorldBarrierQueue`) with per-world scratch isolation (`HopperBlockEntity`, `BlockEntity`, `ActivationRange`, `CraftBlockEntityState`, `CraftEventFactory`, `ChunkTaskScheduler`, `RandomSequences`, `ServerLevel.currentlyTickingEntity`). Defaults to `enabled: false`; inspect with `/ulyx mspt world`. See [WORLD-TICKING.md](WORLD-TICKING.md).
- **S20 Movement checks:** `settings.moved-wrongly-threshold` and `settings.moved-too-quickly-multiplier` in `spigot.yml` default to `Double.MAX_VALUE` (`1.7976931348623157E308`), applied once via `ulyxspigot-migrations.*` markers with right-associative `(i * speed)` evaluation to avoid `0.0 * Infinity` `NaN` edge cases. Enforcement is delegated to packet-level anticheats such as GrimAC; lower back to `0.0625` / `10.0` at any time.
- **Anti-Xray:** Paper's `ChunkPacketBlockControllerAntiXray` engine is optimized with bit-identical packet output and RNG parity (`3.56x–5.10x` faster in `HIDE`, `1.81x–2.30x` in `OBFUSCATE` / `OBFUSCATE_LAYER`, `0 B` heap allocation inside `obfuscate`). The `config/paper-world-defaults.yml` preset defines `32` `hidden-blocks` and `12` `replacement-blocks` (`enabled: false` by default). Three opt-in extensions in `ulyxspigot/ulyxspigot.yml` (all `enabled: false`): `anti-xray.block-entities`, `anti-xray.line-of-sight`, and `anti-xray.mining-alerts` (`/ulyx antixray [status|inspect|reset]`).
- **S26 `idle-furnace-backoff`:** Exponential backoff up to `max-ticks: 40` for idle/stuck furnaces with 12 `0-tick` wake-up gates (`performance.idle-furnace-backoff.enabled: false` by default).
- **Async systems:** `asynchronous.data-saving` is **on** by default (ordered UUID snapshots off the tick thread); `tracker`, `mob-spawning`, `packet-sending`, `chunks-sending`, `pathfinding`, `inventory-updates`, and legacy `world-ticking` default to **off**.
- **Metrics (bStats `36282`):** Anonymous aggregate metrics sent every 30 minutes from bStats' background daemon thread (never the tick thread). Opt out via `metrics.enabled: false` in `ulyxspigot/ulyxspigot.yml`, `enabled: false` in `plugins/bStats/config.yml`, or `-Dulyxspigot.metrics.test=true`. Embeds `bstats-base` `3.2.1` under MIT ([`licenses/BSTATS-LICENSE.txt`](licenses/BSTATS-LICENSE.txt)).

## Regression checks (`24` suites)

Run after building:

```bash
python3 test.py
```

`test.py` executes **24 regression suites** (applying `test-src/` overrides for `26.2`), including `PurpurIntegrationRegression`, `ParallelWorldScratchRegression`, `WorldOwnershipGuardRegression`, `ConfigUsageAudit` (`241` shipped `ulyxspigot.yml` keys / `232` active `UlyxConfig` fields), `PerformanceConfigRegression`, wire-level chunk / Anti-Xray / BlockEntity / line-of-sight tests (including `LevelChunkSection`'s `fluidCount` short), S20 movement defaults, S26 furnace & hopper backoff, redstone/teleport fixes, ordered saves, map palette deduplication, and `MetricsRegression`.

Integration probes (require PyYAML and a disposable accepted EULA file):

- `python3 tools-sv/integration/test_transfers.py /path/to/eula.txt --mc 26.2`
- `python3 tools-sv/integration/test_multiworld_parallel.py /path/to/eula.txt --mc 26.2`

## GitHub Actions & releases

Pushes and pull requests targeting `ver/26.2` build and test on JDK `25`. Releases created from `ver/26.2` use tag format `ulyxspigot-26.2-0.1.0-<shortsha>` and publish **3 assets**:

- `UlyxSpigot-26.2-0.1.0.jar`
- `UlyxSpigot-26.2-0.1.0.jar.sha256`
- `build-info.txt`

Existing historical releases (including `universespigot-1.21.11-hmm`, `ulyxspigot-0.1.0-c1ab584d9dcf`, and `ulyxspigot-0.1.0-cf9ea71e517e`) are never overwritten, and reruns upload only missing assets without `--clobber`.

Manual KingHost verification (`kinghost-test.yml`, default `dry_run`) requires the panel server to be `offline` beforehand, boots once in a disposable `ulyxci-<run-id>` world, verifies `Done`, deletes only that temporary world, restores `server.properties` from an in-memory snapshot, and leaves the server `offline`.

## Upstream & licensing

Based on [Purpur](https://github.com/PurpurMC/Purpur) (MIT License, [`PurpurMC/Purpur@ver/26.2`](https://github.com/PurpurMC/Purpur/tree/ver/26.2)), which builds on [Paper](https://github.com/PaperMC/Paper) (including Bukkit, CraftBukkit, Spigot, and Moonrise). Includes recovered UlyxSpigot and [Pufferfish](https://github.com/pufferfish-gg/Pufferfish)-derived changes, plus `bstats-base` `3.2.1` (MIT). See [LICENSE.md](LICENSE.md), [`licenses/MIT.md`](licenses/MIT.md), [`licenses/GPL.md`](licenses/GPL.md), [`licenses/BSTATS-LICENSE.txt`](licenses/BSTATS-LICENSE.txt), and [PROVENANCE.md](PROVENANCE.md). Minecraft and upstream server binaries are not included in Git.
