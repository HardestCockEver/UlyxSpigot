# UlyxSpigot

Minecraft Java 1.21.11 server fork based on Paper build 133 (55000b168182ade302b22cdcd118e8d11547fb89).

The UlyxSpigot version stays fixed at [`0.1.0`](VERSION). Use the Git commit to identify individual builds.

## Build from a clean clone

Linux: install a full JDK 21, Python 3.10+, curl and GNU patch. Run `python3 build.py`. The first build downloads pinned inputs and verifies SHA-256. Output: `UlyxSpigot-0.1.0.jar`. No original Ulyx server or UniverseSpigot JAR is required.

The build reconstructs the official Paper server, runs Vineflower 1.11.2 on the affected classes and applies per-file unified diffs from `paper-server/patches/sources`. Inspect generated sources in `work/generated`. Edit patches or regenerate them from `work/base-paper` and `work/base-extra`; changes made only in the generated tree are overwritten. Fork Java lives in `paper-server/src/main/java` and `paper-api/src/main/java`. The build compiles the files in `tools-sv/sources.txt` and the map API changes, keeping unmodified classes from the pinned Paper release. This is a custom patch build, not Gradle paperweight.

## Run and tune

Run the built JAR in a dedicated directory with `java --add-modules jdk.incubator.vector -jar UlyxSpigot-0.1.0.jar --nogui`. Follow the Minecraft EULA instructions on first launch. See [defaults](paper-server/src/main/resources/configurations/ulyxspigot.yml). Back up existing configurations and worlds when migrating. Legacy settings are reported in the server log; the template is version 2.

* `performance.map-palette-deduplication`: optional bounded per-image dictionary for plugin map images. Transparent pixels use index zero. A noisy image or large palette falls back to the normal matcher. Off by default. Paper cache integrations take precedence.
* `performance.ticking.world.staggerItemMergeSearch`: spread merge scans by entity ID. The moving and stationary intervals default to 2 and 40 ticks.
* `performance.hoppers.throttleFullTargetContainer`: positive cooldown in ticks, disabled at -1. Test with redstone farms before enabling.
* `performance.hoppers.idle-backoff.enabled`: backs off empty hopper probes up to `max-ticks` (8 by default), with live input checks and regular transfer cooldowns. Disabled by default.
* `performance.dirty-inventory-tracking`: avoids work on unchanged empty slots while still checking the client's slot state. Disabled by default.
* `performance.player-autosave-budget.enabled`: limits periodic player snapshots by time (`microseconds`, default 1500) and Paper's per-tick save cap. It always allows the first due save and leaves explicit saves and shutdown saves outside the budget. Disabled by default.
* `performance.collect-world-mspt`: collect timing data without parallel world mutation. Live entity tracking, pathfinding, chunk serialization and spawning run on the owning thread. `asynchronous.data-saving.enabled` moves player snapshot compression and writes to ordered workers.
* Scheduler changes require restart. Tick intervals larger than 1 change simulation timing. World save suppression can increase memory usage and discard progress. Keep it off for persistent worlds.

## Checks

The following `performance` switches are independent. `particle-broadcast.early-cull` checks the world and squared distance before Bukkit visibility, and creates the broadcast packet only for a valid recipient. `particle-broadcast.limit-ambient` is opt-in: the default `ambient-radius` of 24 applies to selected smoke, ash, leaves and spores. Forced particles, always-visible particles and targeted sends retain their original range.

`fast-packet-filters` checks packet types before looking up sound and particle options. `item-merge-prefilter` avoids wall raycasts for incompatible item stacks when Paper's wall protection is on and the merge budget is unlimited. `skip-exhausted-merge-scans` avoids neighbour queries after the configured per-world merge budget is spent. With the default unlimited budget the latter does not impose a cap.

Run `python3 test.py` after building. It checks ordered save jobs, item scheduling, real scheduled tick queues, limiter recovery, and map output against scalar results. Palette timings measure 128x128 synthetic images, not overall TPS. JVM verification and named-class symbol checks run during the build. Test your plugins, backups and workload separately before deploying.

Run `python3 tools-sv/integration/test_transfers.py /path/to/eula.txt` with PyYAML and an accepted Minecraft EULA to check hopper transfers and item conservation across a restart on temporary localhost worlds, with all three switches off and on. When running as root, set `PROBE_USER` to an unprivileged account.

## Upstream

Based on [Paper](https://github.com/PaperMC/Paper), including Bukkit, CraftBukkit, Spigot and Moonrise. Includes recovered UlyxSpigot and Pufferfish-derived changes. See [licensing](LICENSE.md). Minecraft and the upstream server binaries are not included.
