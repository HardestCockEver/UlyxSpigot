# UlyxSpigot

Multi-version Minecraft Java server fork based on Paper:

| Minecraft | Folder | Paper build | Paper commit | Java | Output JAR |
| --- | --- | --- | --- | --- | --- |
| `1.21.11` | [`1.21.11/`](1.21.11/) | `#133` (`STABLE`) | `55000b168182ade302b22cdcd118e8d11547fb89` | JDK `21` | `UlyxSpigot-1.21.11-0.1.0.jar` |
| `26.2` | [`26.2/`](26.2/) | `#135` (`STABLE`) | `e4d6dfd1597968e78a3d405dce73d1d1f14a4b81` | JDK `25` | `UlyxSpigot-26.2-0.1.0.jar` |

The UlyxSpigot version stays fixed at [`0.1.0`](VERSION). Use the Git commit to identify individual builds.

The bootstrap, Bukkit version, `--version` and `/version` report the fork version. `tools-sv/BrandOutput.java` updates the inner manifest and selected display strings when packaging. Upstream build metadata, compatibility identifiers, plugin namespaces and saved data keys are retained. The version command points to this repository instead of comparing fork builds to upstream releases.

## Repository layout

- `1.21.11/` & `26.2/`: per-version `version.json`, `lists/{paper.list, extra.list, sources.txt}`, `patches/sources/` (`122` patches each), `src/main/java/` (`41` custom server files each), `src/main/resources/configurations/{ulyxspigot.yml, pufferfish.yml}`, `api-src/main/java/` (`5` SIMD/map API files each), and optional `test-src/` version-specific regression overrides.
- `tools-sv/`: shared multi-version build, packaging, branding, verification, regression (`23` suites), update-discovery (`jdk_util.py`, `materialize.py`, `package.py`, `BrandOutput.java`, `ApiCheck.java`, `Verify.java`), integration probes, and benchmark tooling.
- `build.py` / `source-build.py` / `test.py` / `update-paper.py`: unified cross-platform CLI entry points (`--mc 1.21.11|26.2|all`).
- Zero `.jar` files are tracked in Git (`gradle/wrapper/gradle-wrapper.jar`, `sv-source/`, `fork/`, and unused upstream Paper source trees were removed on 2026-12-27; see [PROVENANCE.md](PROVENANCE.md)).

## Build from a clean clone

Install Python 3.10+, `curl`, GNU `patch`, JDK 21 (for `1.21.11`) and/or JDK 25 (for `26.2`). Run:

```bash
python3 build.py --mc 1.21.11   # outputs UlyxSpigot-1.21.11-0.1.0.jar
python3 build.py --mc 26.2      # outputs UlyxSpigot-26.2-0.1.0.jar
python3 build.py --mc all       # builds every version folder
```

Pass `--java-home <path>` to override JDK auto-discovery (`tools-sv/jdk_util.py` checks `ULYX_JAVA_<N>_HOME`, `JAVA_HOME_<N>_X64`, `JAVA_HOME`, and standard install paths). The first build downloads pinned Paper/Vineflower/dependency artifacts and verifies SHA-256 hashes.

The build reconstructs the official Paper server inside `work/<mc>/`, runs Vineflower (`1.11.2` for `1.21.11`, `1.12.0` for `26.2`) on the affected classes, and applies per-file unified diffs from `<mc>/patches/sources/` with `--fuzz=0`. Inspect generated sources in `work/<mc>/generated/`. Edit patches or regenerate them from `work/<mc>/base-paper` and `work/<mc>/base-extra`; changes made only in the generated tree are overwritten.

## Updating Paper builds (`update-paper.py`)

Paper updates are queried from PaperMC Fill v3 (`https://fill.papermc.io/v3/projects/paper/...`; legacy v2 returns `410 Gone`):

```bash
python3 update-paper.py --discover --mc all   # list newest PaperMC MC versions
python3 update-paper.py --check --mc all      # check 1.21.11 and 26.2 pinned builds
python3 update-paper.py --apply --mc 26.2     # update 26.2/version.json (add --verify-build to rebuild+test)
```

`.github/workflows/update-paper.yml` runs on a weekly cron or manual dispatch (`mode=check|discover|apply`).

## Run and tune

See [the UniverseSpigot comparison and port status](UNIVERSE.md) and [parallel world ticking architecture](WORLD-TICKING.md). Asynchronous tracking, mob counting, and experimental parallel world ticking default to **off**. Use a restart when changing worker or thread options. `behavior.disableBlockTicking`, `disableFluidTicking` and `disableBlockEvents` can stall farms and accumulate queued work; leave them off for survival.

Run the built JAR in a dedicated directory with:

```bash
java --add-modules jdk.incubator.vector -jar UlyxSpigot-1.21.11-0.1.0.jar --nogui
# or (requires Java 25+)
java --add-modules jdk.incubator.vector -jar UlyxSpigot-26.2-0.1.0.jar --nogui
```

Follow the Minecraft EULA instructions on first launch. See [`1.21.11/src/main/resources/configurations/ulyxspigot.yml`](1.21.11/src/main/resources/configurations/ulyxspigot.yml) and [`26.2/src/main/resources/configurations/ulyxspigot.yml`](26.2/src/main/resources/configurations/ulyxspigot.yml) for defaults. Back up existing configurations and worlds when migrating.

### Metrics (bStats)

UlyxSpigot registers anonymous [bStats](https://bstats.org) metrics as service `36282` so usage can be counted in aggregate. Data is sent every 30 minutes from a background daemon thread — never from the tick thread — and contains only platform fields (player count, online mode, versions, Java/OS, core count) plus the fixed fork version. Opt out with `metrics.enabled: false` in `ulyxspigot/ulyxspigot.yml`; the global `enabled: false` in `plugins/bStats/config.yml` is also respected. Setting `-Dulyxspigot.metrics.test=true` disables metrics entirely. The embedded bStats library is `bstats-base` 3.2.1 under the MIT license in [`licenses/BSTATS-LICENSE.txt`](licenses/BSTATS-LICENSE.txt).

### GitHub Actions, releases and KingHost

Pushes to `main`, pull requests, and manual `workflow_dispatch` runs build and test both versions in parallel (`1.21.11` on JDK 21, `26.2` on JDK 25) via `.github/workflows/ci.yml`. Pushes to `main` (or manual dispatch from `main`) trigger `.github/workflows/release.yml` to publish a GitHub Release tagged `ulyxspigot-0.1.0-<shortcommit>` with **5 assets**:

- `UlyxSpigot-1.21.11-0.1.0.jar` and `.sha256`
- `UlyxSpigot-26.2-0.1.0.jar` and `.sha256`
- `build-info.txt`

Existing releases (including `universespigot-1.21.11-hmm` and prior `ulyxspigot-0.1.0-*` tags) are never overwritten, and reruns only upload missing assets without `--clobber`.

The manual KingHost workflow (`.github/workflows/kinghost-test.yml`, secrets `KINGHOST_API_TOKEN` and `KINGHOST_SERVER_ID`) defaults to a read-only `dry_run` and accepts `mc_version` (`1.21.11` default, or `26.2`). `deploy_test` requires the server to be offline first, replaces `server.jar`, boots once in a disposable `ulyxci-<run-id>` world, verifies `Done`, stops the server, deletes only that temporary world, restores the original `level-name` in `server.properties` from an in-memory snapshot, and leaves the panel server `offline`.

Additional verification workflows run on topic/integration branches or manual dispatch:
* `.github/workflows/bootstrap-evidence.yml`: matrix (`1.21.11`, `26.2`) startup, CLI `--version`/`--help`, EULA first-start, console/in-game `/version`, TCP status ping (protocol `774` / `776`), `minecraft:brand`, port-bind failure logs, and static bytecode brand scans.
* `.github/workflows/multiworld-parallel.yml`: matrix (`1.21.11`, `26.2`) live 4-world Parallel World Ticking integration probe + restart conservation.
* `.github/workflows/antixray-check.yml`: ABBA microbenchmarks, bit-for-bit chunk packet equivalence checks, and a disposable live TCP wire probe.
* `.github/workflows/update-paper.yml`: automated PaperMC Fill v3 update checker/applier.
* `.github/workflows/mineflayer-stress.yml`: 50-bot Mineflayer physics, heavy redstone/hopper/furnace farm, radial chunk-loading, and Anti-Xray stress suite.

### Parallel World Ticking (`experimental.parallel-world-ticking`)

Opt-in multi-world ticking is implemented for both `1.21.11` and `26.2` using a **Dynamic Per-Tick World Lease** model (`UlyxParallelWorldTicker`, `UlyxWorldTickThread`, `CrossWorldBarrierQueue`) with per-world scratch isolation (`HopperBlockEntity`, `BlockEntity`, `ActivationRange`, `CraftBlockEntityState`, `CraftEventFactory`, `ChunkTaskScheduler`, `RandomSequences`, `ServerLevel.currentlyTickingEntity`).

```yaml
experimental:
  parallel-world-ticking:
    enabled: false             # Keep off when running plugins assuming single-threaded cross-world mutation
    threads: 0                 # 0 = auto (up to min(activeWorlds - 1, availableProcessors - 1))
    min-active-worlds: 2
    min-average-mspt: 0.0
    pinned-coordinator-worlds: []
```

Inspect runtime stats via `/ulyx mspt world`. See [WORLD-TICKING.md](WORLD-TICKING.md) for measured 4-world probe stats and Bukkit plugin compatibility caveats.

### Movement checks

`settings.moved-wrongly-threshold` and `settings.moved-too-quickly-multiplier` in `spigot.yml` default to `Double.MAX_VALUE` (`1.7976931348623157E308`), applied once with `ulyxspigot-migrations.*` markers so administrator-customized values are never overwritten. Movement enforcement is delegated to dedicated packet-level anticheats such as GrimAC (with right-associative `(i * speed)` evaluation preventing `0.0 * Infinity` `NaN` edge cases). Administrators can lower them back to `0.0625` and `10.0` at any time. (`1.21.11` preserves Spigot `config-version: 12`; `26.2` preserves `config-version: 13`.)

### Anti-Xray

Paper's built-in Anti-Xray engine (`ChunkPacketBlockControllerAntiXray`, `BitStorageReader`, `BitStorageWriter`) is optimized with bit-identical packet output and RNG call parity (`3.56x–5.10x` faster in `HIDE`, `1.81x–2.30x` in `OBFUSCATE` / `OBFUSCATE_LAYER`, and `0 B` heap allocation inside `obfuscate`). The compiled `anticheat.anti-xray` preset in `config/paper-world-defaults.yml` covers `32` `hidden-blocks` and `12` `replacement-blocks` (still `enabled: false` by default). Three opt-in extensions in `ulyxspigot/ulyxspigot.yml` (all `enabled: false` by default): `anti-xray.block-entities`, `anti-xray.line-of-sight`, and `anti-xray.mining-alerts` (`/ulyx antixray [status|inspect|reset]`).

### Core & adaptive `performance` options

See [PERFORMANCE.md](PERFORMANCE.md) for the full option audit covering `map-palette-deduplication`, `staggerItemMergeSearch`, hopper/furnace idle backoff (`idle-furnace-backoff.enabled`), `dirty-inventory-tracking`, `player-autosave-budget`, `collect-world-mspt` (telemetry-only), `asynchronous.data-saving` (on by default), `adaptive-entity-tracking`, `adaptive-mob-ai`, `chunk-send-budget`, `redundant-metadata-suppression`, `particle-broadcast.*`, `fast-packet-filters`, `item-merge-prefilter`, and `skip-exhausted-merge-scans`.

## Checks

Run `python3 test.py --mc 1.21.11`, `python3 test.py --mc 26.2`, or `python3 test.py --mc all` after building. Each version executes **23 regression suites** (including `ParallelWorldScratchRegression`, `WorldOwnershipGuardRegression`, `ConfigUsageAudit` across all `241` shipped `ulyxspigot.yml` keys / `232` active `UlyxConfig` fields, `PerformanceConfigRegression`, wire-level chunk/Anti-Xray/BlockEntity/line-of-sight checks, movement defaults, furnace & hopper backoff, redstone/teleport fixes, ordered saves, map palette deduplication, and `MetricsRegression`).

Integration probes (require PyYAML and an accepted Minecraft EULA passed as a disposable temp file):
- `python3 tools-sv/integration/test_transfers.py /path/to/eula.txt --mc <1.21.11|26.2>`
- `python3 tools-sv/integration/test_multiworld_parallel.py /path/to/eula.txt --mc <1.21.11|26.2>`

## Upstream

Based on [Paper](https://github.com/PaperMC/Paper), including Bukkit, CraftBukkit, Spigot and Moonrise. Includes recovered UlyxSpigot and Pufferfish-derived changes. See [licensing](LICENSE.md) and [PROVENANCE.md](PROVENANCE.md). Minecraft and the upstream server binaries are not included.
