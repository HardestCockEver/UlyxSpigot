# UlyxSpigot

High-performance Minecraft Java server fork based on **Purpur** (MIT License, [`PurpurMC/Purpur`](https://github.com/PurpurMC/Purpur)), organized in a PurpurMC-style **one branch per Minecraft version** layout.

> **`main` is a lightweight navigation & shared documentation branch.** Server source trees (`src/`, `api-src/`, `patches/`, `1.21.11/`, `26.2/`) are not stored on `main` — switch to the branch matching your target Minecraft version below.

## Supported branches

| Branch | Minecraft | Upstream Purpur | Paper base | JDK | Output JAR | Release tag format |
| --- | --- | --- | --- | --- | --- | --- |
| [`ver/1.21.11`](https://github.com/HardestCockEver/UlyxSpigot/tree/ver/1.21.11) | `1.21.11` (protocol `774`) | `#2568` (`f57bd865`) | `#133` (`STABLE`) | JDK `21` | `UlyxSpigot-1.21.11-0.1.0.jar` | `ulyxspigot-1.21.11-0.1.0-<shortsha>` |
| [`ver/26.2`](https://github.com/HardestCockEver/UlyxSpigot/tree/ver/26.2) | `26.2` (protocol `776`) | `#2633` (`3f5d9c0e`) | `#135` (`STABLE`) | JDK `25` | `UlyxSpigot-26.2-0.1.0.jar` | `ulyxspigot-26.2-0.1.0-<shortsha>` |

Each version branch builds cleanly from its repository root with `python3 build.py`, runs **27 regression suites** with `python3 test.py`, tracks upstream Purpur API v2 builds via `python3 update-purpur.py --check|--discover|--apply`, and publishes **3 release assets** (JAR, `.sha256`, `build-info.txt`). The fork version label stays fixed at [`0.1.0`](VERSION); commits and release tags identify individual builds.

## Quick start

```bash
# Minecraft 1.21.11 (JDK 21, Purpur #2568)
git clone https://github.com/HardestCockEver/UlyxSpigot.git
cd UlyxSpigot
git checkout ver/1.21.11
python3 build.py
python3 test.py

# Minecraft 26.2 (JDK 25, Purpur #2633)
git checkout ver/26.2
python3 build.py
python3 test.py
```

Run the packaged server with:

```bash
java --add-modules jdk.incubator.vector -jar UlyxSpigot-<mc>-0.1.0.jar --nogui
```

## Key features across version branches

- **Full `purpur.yml` + Purpur API:** Rebased directly on Purpur (`PurpurConfig` + `PurpurWorldConfig`, `settings.server-mod-name: UlyxSpigot`, `/purpur`, Purpur `/tpsbar`, and `PurpurVersionFetcher` override pointing updates to this repository). Coexists cleanly with `ulyxspigot/ulyxspigot.yml`, `pufferfish.yml`, `spigot.yml`, and `config/paper-world-defaults.yml`.
- **Parallel World Ticking (opt-in):** Dynamic Per-Tick World Lease ticker (`experimental.parallel-world-ticking.enabled: false` by default) with per-world scratch isolation and deterministic coordinator end-of-tick barrier (`/ulyx mspt world`). See [WORLD-TICKING.md](WORLD-TICKING.md).
- **S20 Movement defaults:** `settings.moved-wrongly-threshold` and `settings.moved-too-quickly-multiplier` in `spigot.yml` default to `Double.MAX_VALUE` (one-time migration with right-associative `(i * speed)` `NaN` protection) for clean coexistence with GrimAC and other packet-level anticheats.
- **Anti-Xray optimizations & 3 opt-in extensions:** Bit-identical `ChunkPacketBlockControllerAntiXray` optimizations (`0 B` heap allocation inside `obfuscate`), preset `32` `hidden-blocks` / `12` `replacement-blocks` (`enabled: false`), plus `anti-xray.block-entities`, `anti-xray.line-of-sight`, and `anti-xray.mining-alerts` (`/ulyx antixray [status|inspect|reset]`).
- **S26 `idle-furnace-backoff`:** Exponential backoff up to `max-ticks: 40` for idle/stuck furnaces with 12 `0-tick` wake-up gates (`enabled: false` by default).
- **Async systems:** `asynchronous.data-saving` is **on** by default (ordered UUID snapshots); experimental async tracker, mob spawning, packet/chunk sending, pathfinding, and inventory updates remain **off** by default.
- **Metrics (bStats `36282`):** Anonymous aggregate metrics sent every 30 minutes from bStats' background daemon thread (two-layer opt-out + `-Dulyxspigot.metrics.test=true`). Embeds `bstats-base` `3.2.1` (MIT, [`licenses/BSTATS-LICENSE.txt`](licenses/BSTATS-LICENSE.txt)).

## Shared documentation & audits

- [ROADMAP.md](ROADMAP.md) — roadmap, historical milestones, and verbatim review prompts.
- [WORLD-TICKING.md](WORLD-TICKING.md) — Parallel World Ticking architecture and probe metrics.
- [PERFORMANCE.md](PERFORMANCE.md) — configuration & optimization audit.
- [UNIVERSE.md](UNIVERSE.md) — UniverseSpigot comparison and port status.
- [PROVENANCE.md](PROVENANCE.md) — upstream provenance and clean-repo guarantees (`0` tracked `.jar` files).
- [`audits/2026-12-28/leaf-comparative-study-and-optimizations.md`](audits/2026-12-28/leaf-comparative-study-and-optimizations.md) — Wave 4 Leaf comparative study, 4-pillar optimizations, 8 upstream flaws fixed, and 15/15 red-team verification.
- [`audits/2026-12-27/purpur-integration-and-branches.md`](audits/2026-12-27/purpur-integration-and-branches.md) — Purpur rebase and per-version branch migration audit.

## Historical releases

Existing tags and releases are preserved and never overwritten:

- [`ulyxspigot-1.21.11-0.1.0-5ca25f355868`](https://github.com/HardestCockEver/UlyxSpigot/releases/tag/ulyxspigot-1.21.11-0.1.0-5ca25f355868) (Wave 4 Purpur `1.21.11`, Latest)
- [`ulyxspigot-26.2-0.1.0-36b288757ac0`](https://github.com/HardestCockEver/UlyxSpigot/releases/tag/ulyxspigot-26.2-0.1.0-36b288757ac0) (Wave 4 Purpur `26.2`)
- [`ulyxspigot-1.21.11-0.1.0-868662384243`](https://github.com/HardestCockEver/UlyxSpigot/releases/tag/ulyxspigot-1.21.11-0.1.0-868662384243) (Wave 3 Purpur `1.21.11`)
- [`ulyxspigot-26.2-0.1.0-b26109b0f215`](https://github.com/HardestCockEver/UlyxSpigot/releases/tag/ulyxspigot-26.2-0.1.0-b26109b0f215) (Wave 3 Purpur `26.2`)
- [`ulyxspigot-0.1.0-c1ab584d9dcf`](https://github.com/HardestCockEver/UlyxSpigot/releases/tag/ulyxspigot-0.1.0-c1ab584d9dcf) (prior multi-version Paper release)
- [`ulyxspigot-0.1.0-cf9ea71e517e`](https://github.com/HardestCockEver/UlyxSpigot/releases/tag/ulyxspigot-0.1.0-cf9ea71e517e) (prior Paper release)
- [`universespigot-1.21.11-hmm`](https://github.com/HardestCockEver/UlyxSpigot/releases/tag/universespigot-1.21.11-hmm) (archived historical release)

## Licensing & attribution

Based on [Purpur](https://github.com/PurpurMC/Purpur) (MIT License) and [Paper](https://github.com/PaperMC/Paper) (including Bukkit, CraftBukkit, Spigot, and Moonrise), with recovered UlyxSpigot and [Pufferfish](https://github.com/pufferfish-gg/Pufferfish)-derived changes and `bstats-base` `3.2.1` (MIT). See [LICENSE.md](LICENSE.md), [`licenses/MIT.md`](licenses/MIT.md), [`licenses/GPL.md`](licenses/GPL.md), and [`licenses/BSTATS-LICENSE.txt`](licenses/BSTATS-LICENSE.txt). Minecraft and upstream server binaries are not included.
