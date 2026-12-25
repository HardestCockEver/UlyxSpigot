#!/usr/bin/env python3
"""Mineflayer 1.21.11 physics + heavy redstone farm + chunk-loading + options stress runner.

Supports two isolated execution targets:
  --target local:
      Runs disposable UlyxSpigot instances + UlyxBenchProbe.jar + Node.js Mineflayer swarm
      inside /tmp (eula.txt created strictly inside /tmp), testing baseline, all Ulyx
      optimizations, Anti-Xray HIDE (mode 1) and OBFUSCATE (mode 2), plus an isolated
      diagnostic audit of UlyxRedstoneLimiter & experimental movement options.

  --target kinghost (requires --confirm isolated-kinghost-bench):
      Uses KINGHOST_API_TOKEN & KINGHOST_SERVER_ID (masked & redacted everywhere).
      Stops KingHost to offline if running, snapshots original server.properties, bukkit.yml,
      spigot.yml, config/paper-global.yml, config/paper-world-defaults.yml and
      ulyxspigot/ulyxspigot.yml in RAM with SHA-256 verification, uploads server.jar (left in
      place) and temporary plugins/UlyxBenchProbe.jar, runs the full 4-phase Mineflayer suite
      against isolated temporary world ulyxbench-<run_id> via POST /command, and in a mandatory
      finally block stops the server, deletes plugins/UlyxBenchProbe.jar and all 3 temporary
      world folders (<world>, <world>_nether, <world>_the_end), restores every original config
      file byte-for-byte (verified by SHA-256), and confirms the server is offline.
"""
from __future__ import annotations

from pathlib import Path
import argparse
import copy
import hashlib
import json
import os
import queue
import re
import secrets
import shutil
import socket
import subprocess
import sys
import tempfile
import threading
import time
import urllib.error
import urllib.parse
import urllib.request
import zipfile
import yaml


REPO_ROOT = Path(__file__).resolve().parents[2]
BENCH_DIR = Path(__file__).resolve().parent
VERSION = (REPO_ROOT / "VERSION").read_text(encoding="utf-8").strip()
DEFAULT_JAR = REPO_ROOT / f"UlyxSpigot-{VERSION}.jar"
ULYX_TEMPLATE = REPO_ROOT / "paper-server/src/main/resources/configurations/ulyxspigot.yml"

FLAT_GENERATOR_SETTINGS = json.dumps(
    {
        "layers": [
            {"block": "minecraft:bedrock", "height": 1},
            {"block": "minecraft:deepslate", "height": 16},
            {"block": "minecraft:deepslate_diamond_ore", "height": 2},
            {"block": "minecraft:deepslate", "height": 14},
            {"block": "minecraft:stone", "height": 24},
            {"block": "minecraft:iron_ore", "height": 2},
            {"block": "minecraft:stone", "height": 4},
            {"block": "minecraft:dirt", "height": 2},
            {"block": "minecraft:grass_block", "height": 1},
        ],
        "biome": "minecraft:plains",
    },
    separators=(",", ":"),
)

KINGHOST_TRACKED_CONFIGS = (
    "server.properties",
    "bukkit.yml",
    "spigot.yml",
    "config/paper-global.yml",
    "config/paper-world-defaults.yml",
    "ulyxspigot/ulyxspigot.yml",
)

_SENSITIVE_VALUES: list[str] = []


def register_secret(value: str) -> None:
    cleaned = (value or "").strip()
    if len(cleaned) >= 4 and cleaned not in _SENSITIVE_VALUES:
        _SENSITIVE_VALUES.append(cleaned)
        if os.environ.get("GITHUB_ACTIONS") == "true":
            sys.stdout.write(f"::add-mask::{cleaned}\n")
            sys.stdout.flush()


def redact(text: str) -> str:
    out = str(text)
    for secret in _SENSITIVE_VALUES:
        if secret:
            out = out.replace(secret, "***REDACTED***")
    return out


def log(msg: str) -> None:
    print(redact(msg), flush=True)


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def safe_component(value: str) -> str:
    cleaned = re.sub(r"[^A-Za-z0-9_-]+", "-", value).strip("-")
    return (cleaned or str(int(time.time())))[:40]


def allocate_free_port() -> int:
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
        sock.bind(("127.0.0.1", 0))
        return int(sock.getsockname()[1])


def compile_bench_probe(work_dir: Path) -> Path:
    """Compile BenchProbePlugin.java against work/new-api.jar and smoke/libraries."""
    api_jar = REPO_ROOT / "work/new-api.jar"
    source_jar = REPO_ROOT / "work/source.jar"
    if not api_jar.is_file():
        raise RuntimeError(f"Missing {api_jar}; run python3 build.py first")
    classes_dir = work_dir / "probe_classes"
    classes_dir.mkdir(parents=True, exist_ok=True)
    cp_entries = [api_jar]
    if source_jar.is_file():
        cp_entries.append(source_jar)
    cp_entries.extend(sorted((REPO_ROOT / "smoke/libraries").rglob("*.jar")))
    subprocess.run(
        [
            "javac",
            "-proc:none",
            "-encoding",
            "UTF-8",
            "-cp",
            os.pathsep.join(map(str, cp_entries)),
            "-d",
            str(classes_dir),
            str(BENCH_DIR / "BenchProbePlugin.java"),
        ],
        check=True,
    )
    probe_jar = work_dir / "UlyxBenchProbe.jar"
    plugin_yml = (
        "name: UlyxBenchProbe\n"
        "main: org.ulyxspigot.bench.BenchProbePlugin\n"
        "version: '0.1.0'\n"
        "api-version: '1.21'\n"
        "folia-supported: true\n"
        "softdepend:\n"
        "  - PlaceholderAPI\n"
        "  - PacketEvents\n"
        "commands:\n"
        "  ulyxbench:\n"
        "    description: Disposable UlyxSpigot Mineflayer & farm benchmark controller\n"
        "    usage: /ulyxbench <status|open_arena|close_arena|reset_bots|run_window|dash|verify|repro_limiter|shutdown>\n"
    )
    manifest = "Manifest-Version: 1.0\npaperweight-mappings-namespace: mojang\n\n"
    with zipfile.ZipFile(probe_jar, "w", zipfile.ZIP_DEFLATED) as zf:
        for cls in sorted(classes_dir.rglob("*.class")):
            zf.write(cls, cls.relative_to(classes_dir).as_posix())
        zf.writestr("plugin.yml", plugin_yml)
        zf.writestr("META-INF/MANIFEST.MF", manifest)
    log(f"Compiled UlyxBenchProbe.jar ({probe_jar.stat().st_size} bytes, sha256={sha256_bytes(probe_jar.read_bytes())})")
    return probe_jar


def prepare_bot_runner(work_dir: Path) -> Path:
    """Install Mineflayer dependencies inside /tmp so the Git working tree stays 100% clean."""
    bot_dir = work_dir / "bot_runner"
    bot_dir.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(BENCH_DIR / "package.json", bot_dir / "package.json")
    shutil.copyfile(BENCH_DIR / "bot_swarm.mjs", bot_dir / "bot_swarm.mjs")
    npm_bin = shutil.which("npm")
    if not npm_bin:
        raise RuntimeError("Node.js / npm is required on PATH to run Mineflayer swarm")
    subprocess.run(
        [npm_bin, "install", "--no-audit", "--no-fund", "--loglevel=error"],
        cwd=bot_dir,
        check=True,
        timeout=240,
    )
    # Record resolved package versions for audit provenance
    resolved = {}
    for pkg in ("mineflayer", "minecraft-protocol", "minecraft-data", "prismarine-chunk", "prismarine-physics"):
        pkg_json = bot_dir / "node_modules" / pkg / "package.json"
        if pkg_json.is_file():
            resolved[pkg] = json.loads(pkg_json.read_text(encoding="utf-8")).get("version")
    (bot_dir / "resolved-versions.json").write_text(json.dumps(resolved, indent=2), encoding="utf-8")
    log(f"Installed Mineflayer stack in disposable dir: {json.dumps(resolved)}")
    return bot_dir


def build_profile_configs(profile: str) -> tuple[dict, dict, dict]:
    """Return (ulyx_cfg, paper_global_cfg, paper_world_cfg) for the named profile."""
    ulyx_cfg = yaml.safe_load(ULYX_TEMPLATE.read_text(encoding="utf-8"))
    ulyx_cfg["metrics"]["enabled"] = False

    paper_global = {
        "_version": 31,
        "misc": {
            "max-joins-per-tick": 15,
        },
        "chunk-loading-basic": {
            "player-max-chunk-send-rate": 75.0,
        },
    }
    paper_world: dict = {
        "_version": 31,
        "anticheat": {
            "anti-xray": {
                "enabled": False,
                "engine-mode": 1,
                "max-block-height": 64,
                "update-radius": 2,
            }
        },
    }

    if profile in ("optimized_all", "antixray_hide", "antixray_obfuscate"):
        perf = ulyx_cfg["performance"]
        ulyx_cfg["asynchronous"]["tracker"]["enabled"] = True
        ulyx_cfg["asynchronous"]["chunks-sending"]["enabled"] = True
        ulyx_cfg["asynchronous"]["packet-sending"]["enabled"] = True
        ulyx_cfg["asynchronous"]["mob-spawning"]["enabled"] = True
        ulyx_cfg["experimental"]["reduceChunkMidTickTaskExecution"] = True
        ulyx_cfg["experimental"]["prestartVirtualThreads"] = True
        ulyx_cfg["experimental"]["compactPalettes"] = True
        for key in perf["virtual-threads"]:
            perf["virtual-threads"][key] = True
        perf["adaptive-entity-tracking"] = True
        perf["adaptive-mob-ai"] = True
        perf["redundant-metadata-suppression"] = True
        perf["chunk-send-budget"]["enabled"] = True
        perf["chunk-send-budget"]["microseconds"] = 1000
        perf["dirty-inventory-tracking"] = True
        perf["player-autosave-budget"]["enabled"] = True
        perf["fast-packet-filters"] = True
        perf["collect-world-mspt"] = True
        perf["hoppers"]["enabled"] = True
        perf["hoppers"]["idle-backoff"]["enabled"] = True
        perf["hoppers"]["idle-backoff"]["max-ticks"] = 8
        perf["hoppers"]["throttleFullTargetContainer"] = 8
        ulyx_cfg["sounds"]["disablePistonSounds"] = True
        ulyx_cfg["particles"]["disableSpawnerParticles"] = True

    if profile in ("antixray_hide", "antixray_obfuscate"):
        mode_int = 1 if profile == "antixray_hide" else 2
        mode_str = "HIDE" if profile == "antixray_hide" else "OBFUSCATE"
        paper_world["anticheat"]["anti-xray"]["enabled"] = True
        paper_world["anticheat"]["anti-xray"]["engine-mode"] = mode_int
        # Forward-compatible support if ulyxspigot.yml defines its own anti-xray section (S21..S25)
        for ax_key in ("anti-xray", "antixray"):
            if isinstance(ulyx_cfg.get(ax_key), dict):
                ax_sec = copy.deepcopy(ulyx_cfg[ax_key])
                ax_sec["enabled"] = True
                for mk in ("engine-mode", "mode"):
                    if mk in ax_sec:
                        ax_sec[mk] = mode_int if isinstance(ax_sec[mk], int) else mode_str
                ulyx_cfg[ax_key] = ax_sec

    if profile == "diagnostic_limiter_and_movement":
        ulyx_cfg["limiters"]["redstone"]["enabled"] = True
        ulyx_cfg["limiters"]["redstone"]["maxObserverPerTick"] = 2
        ulyx_cfg["limiters"]["redstone"]["maxPistonPerTick"] = 2
        ulyx_cfg["limiters"]["redstone"]["block-threshold"] = {"OBSERVER": 2}
        ulyx_cfg["experimental"]["reducePlayerChunkSourceUpdates"] = True
        ulyx_cfg["performance"]["optimisePlayerMovement"] = True

    return ulyx_cfg, paper_global, paper_world


def build_server_properties(level_name: str, host_ip: str, port: int, max_players: int = 120) -> str:
    return (
        f"level-name={level_name}\n"
        "level-seed=20261226\n"
        f"server-ip={host_ip}\n"
        f"server-port={port}\n"
        "online-mode=false\n"
        "enforce-secure-profile=false\n"
        f"max-players={max_players}\n"
        "view-distance=6\n"
        "simulation-distance=4\n"
        "network-compression-threshold=256\n"
        "spawn-protection=0\n"
        "pause-when-empty-seconds=-1\n"
        "allow-flight=false\n"
        "generate-structures=false\n"
        "level-type=minecraft\\:flat\n"
        f"generator-settings={FLAT_GENERATOR_SETTINGS}\n"
        "connection-throttle=-1\n"
        "motd=UlyxSpigot Disposable Benchmark\n"
    )


def patch_properties_for_kinghost(original_bytes: bytes | None, level_name: str, port: int) -> bytes:
    """Point KingHost server.properties at isolated benchmark flat world while preserving port/IP."""
    if not original_bytes:
        return build_server_properties(level_name, "0.0.0.0", port).encode("utf-8")
    overrides = {
        "level-name": level_name,
        "level-seed": "20261226",
        "online-mode": "false",
        "enforce-secure-profile": "false",
        "max-players": "120",
        "view-distance": "6",
        "simulation-distance": "4",
        "network-compression-threshold": "256",
        "spawn-protection": "0",
        "pause-when-empty-seconds": "-1",
        "allow-flight": "false",
        "generate-structures": "false",
        "level-type": "minecraft\\:flat",
        "generator-settings": FLAT_GENERATOR_SETTINGS,
        "connection-throttle": "-1",
        "white-list": "false",
    }
    seen: set[str] = set()
    lines = original_bytes.decode("utf-8", "replace").splitlines()
    out_lines: list[str] = []
    for line in lines:
        stripped = line.strip()
        if stripped and not stripped.startswith("#") and "=" in stripped:
            key = stripped.split("=", 1)[0].strip()
            if key in overrides and key not in seen:
                out_lines.append(f"{key}={overrides[key]}")
                seen.add(key)
                continue
        out_lines.append(line)
    for key, val in overrides.items():
        if key not in seen:
            out_lines.append(f"{key}={val}")
    return ("\n".join(out_lines).rstrip() + "\n").encode("utf-8")


def build_bukkit_yml() -> bytes:
    return (
        "settings:\n"
        "  allow-end: false\n"
        "  warn-on-overload: true\n"
        "  connection-throttle: -1\n"
        "spawn-limits:\n"
        "  monsters: 0\n"
        "  animals: 0\n"
        "  water-animals: 0\n"
        "  water-ambient: 0\n"
        "  water-underground-creature: 0\n"
        "  axolotls: 0\n"
        "  ambient: 0\n"
    ).encode("utf-8")


class SwarmController:
    """Manages one Node.js Mineflayer shard child process via JSON-lines over stdin/stdout."""

    def __init__(
        self,
        bot_dir: Path,
        host: str,
        port: int,
        bots: int,
        offset: int = 0,
        total_bots: int | None = None,
        join_delay_ms: int = 90,
    ):
        node_bin = shutil.which("node")
        if not node_bin:
            raise RuntimeError("node binary not found on PATH")
        self.bots = bots
        self.offset = offset
        self.total_bots = total_bots if total_bots is not None else bots
        self.events: queue.Queue[dict] = queue.Queue()
        self.raw_stderr: list[str] = []
        self.proc = subprocess.Popen(
            [
                node_bin,
                "--expose-gc",
                "--max-old-space-size=512",
                str(bot_dir / "bot_swarm.mjs"),
                "--host",
                host,
                "--port",
                str(port),
                "--bots",
                str(bots),
                "--offset",
                str(offset),
                "--total-bots",
                str(self.total_bots),
                "--version",
                "1.21.11",
                "--join-delay-ms",
                str(join_delay_ms),
            ],
            cwd=bot_dir,
            env={**os.environ, "UV_THREADPOOL_SIZE": "2"},
            stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
            text=True,
            bufsize=1,
        )
        self._stdout_thread = threading.Thread(target=self._read_stdout, daemon=True)
        self._stderr_thread = threading.Thread(target=self._read_stderr, daemon=True)
        self._stdout_thread.start()
        self._stderr_thread.start()

    def _read_stdout(self) -> None:
        assert self.proc.stdout is not None
        for line in self.proc.stdout:
            s = line.strip()
            if s.startswith("ULYXSWARM_EVENT "):
                payload = s[len("ULYXSWARM_EVENT ") :]
                try:
                    self.events.put(json.loads(payload))
                except json.JSONDecodeError:
                    pass

    def _read_stderr(self) -> None:
        assert self.proc.stderr is not None
        for line in self.proc.stderr:
            if len(self.raw_stderr) < 80:
                self.raw_stderr.append(line.rstrip())

    def send(self, obj: dict) -> None:
        if self.proc.poll() is None and self.proc.stdin is not None:
            self.proc.stdin.write(json.dumps(obj) + "\n")
            self.proc.stdin.flush()

    def wait_for_event(self, wanted: str, timeout: float) -> dict:
        deadline = time.monotonic() + timeout
        while time.monotonic() < deadline:
            remaining = max(0.1, deadline - time.monotonic())
            try:
                ev = self.events.get(timeout=min(1.0, remaining))
            except queue.Empty:
                if self.proc.poll() is not None:
                    raise RuntimeError(
                        f"Mineflayer swarm exited prematurely (code={self.proc.returncode}). "
                        f"stderr={self.raw_stderr[-10:]}"
                    )
                continue
            if ev.get("event") == "fatal_error":
                raise RuntimeError(f"Mineflayer fatal error: {ev.get('message')}")
            if ev.get("event") == wanted:
                return ev
        raise RuntimeError(f"Timed out waiting for Mineflayer event '{wanted}' after {timeout}s")

    def set_mode(self, mode: str) -> dict:
        self.send({"cmd": "set_mode", "mode": mode})
        deadline = time.monotonic() + 15.0
        while time.monotonic() < deadline:
            ev = self.wait_for_event("mode_ack", 15.0)
            if ev.get("mode") == mode:
                return ev
        raise RuntimeError(f"Timed out waiting for mode_ack={mode}")

    def quit_and_collect(self) -> dict:
        summary: dict = {}
        try:
            if self.proc.poll() is None:
                self.send({"cmd": "quit"})
                ev = self.wait_for_event("summary", 20.0)
                summary = ev.get("summary", {})
                self.proc.wait(timeout=10.0)
        except Exception:
            if self.proc.poll() is None:
                self.proc.kill()
        if self.raw_stderr:
            summary.setdefault("stderrSample", self.raw_stderr[:20])
        return summary


class MultiSwarmController:
    """Shards 40-100 Mineflayer physics bots across multiple Node.js worker processes.

    Prevents single-threaded V8 event-loop / zlib starvation under heavy Anti-Xray OBFUSCATE
    chunk decompression while driving all bots concurrently against the server.
    """

    def __init__(self, bot_dir: Path, host: str, port: int, bots: int, max_shards: int = 4):
        self.total_bots = bots
        shard_count = max(1, min(max_shards, (bots + 11) // 12))
        self.shards: list[SwarmController] = []
        offset = 0
        # Spread joins across shards so aggregate join rate stays ~12-15 bots/sec
        per_shard_delay = max(75, 65 * shard_count)
        for s in range(shard_count):
            count = (bots - offset) // (shard_count - s)
            if count <= 0:
                continue
            self.shards.append(
                SwarmController(
                    bot_dir=bot_dir,
                    host=host,
                    port=port,
                    bots=count,
                    offset=offset,
                    total_bots=bots,
                    join_delay_ms=per_shard_delay,
                )
            )
            offset += count
            if s + 1 < shard_count:
                time.sleep(0.06)

    def wait_for_all_spawned(self, timeout: float = 150.0) -> dict:
        t0 = time.monotonic()
        spawned = 0
        active = 0
        phys = 0
        kicks: list = []
        errors: list = []
        max_join_ms = 0
        for shard in self.shards:
            rem = max(15.0, timeout - (time.monotonic() - t0))
            ev = shard.wait_for_event("all_spawned", timeout=rem)
            spawned += int(ev.get("spawned", 0))
            active += int(ev.get("active", 0))
            phys += int(ev.get("physicsEnabledVerified", 0))
            max_join_ms = max(max_join_ms, int(ev.get("joinDurationMs", 0)))
            kicks.extend(ev.get("kicks") or [])
            errors.extend(ev.get("clientErrors") or [])
        return {
            "event": "all_spawned",
            "shards": len(self.shards),
            "spawned": spawned,
            "active": active,
            "requested": self.total_bots,
            "physicsEnabledVerified": phys,
            "joinDurationMs": max_join_ms,
            "kicks": kicks,
            "clientErrors": errors,
        }

    def set_mode(self, mode: str) -> None:
        for shard in self.shards:
            shard.send({"cmd": "set_mode", "mode": mode})
        for shard in self.shards:
            deadline = time.monotonic() + 15.0
            while time.monotonic() < deadline:
                ev = shard.wait_for_event("mode_ack", 15.0)
                if ev.get("mode") == mode:
                    break

    def quit_and_collect(self) -> dict:
        parts = [shard.quit_and_collect() for shard in self.shards]
        visited_union: set[str] = set()
        kicks: list = []
        disconnects: list = []
        client_errors: list = []
        decode_errors: list = []
        stderr_sample: list[str] = []
        min_ticks: int | None = None
        max_dist = 0.0
        for p in parts:
            for ch in p.get("visitedChunks") or []:
                visited_union.add(str(ch))
            kicks.extend(p.get("kicks") or [])
            disconnects.extend(p.get("unexpectedDisconnects") or [])
            client_errors.extend(p.get("clientErrors") or [])
            decode_errors.extend(p.get("decodeErrors") or [])
            stderr_sample.extend(p.get("stderrSample") or [])
            if p.get("spawnedBots", 0) > 0:
                bt = int(p.get("minBotPhysicsTicks", 0))
                min_ticks = bt if min_ticks is None else min(min_ticks, bt)
            max_dist = max(max_dist, float(p.get("maxSingleBotDistanceBlocks", 0.0)))

        agg = {
            "shards": len(self.shards),
            "requestedBots": self.total_bots,
            "spawnedBots": sum(int(p.get("spawnedBots", 0)) for p in parts),
            "activeBots": sum(int(p.get("activeBots", 0)) for p in parts),
            "physicsEnabledVerified": sum(int(p.get("physicsEnabledVerified", 0)) for p in parts),
            "mode": "idle",
            "totalPhysicsTicks": sum(int(p.get("totalPhysicsTicks", 0)) for p in parts),
            "minBotPhysicsTicks": min_ticks or 0,
            "totalDistanceBlocks": round(sum(float(p.get("totalDistanceBlocks", 0.0)) for p in parts), 2),
            "maxSingleBotDistanceBlocks": round(max_dist, 2),
            "uniqueChunksVisitedBySwarm": len(visited_union),
            "totalChunksLoaded": sum(int(p.get("totalChunksLoaded", 0)) for p in parts),
            "totalChunksUnloaded": sum(int(p.get("totalChunksUnloaded", 0)) for p in parts),
            "totalChunkPaletteReads": sum(int(p.get("totalChunkPaletteReads", 0)) for p in parts),
            "totalForcedMoves": sum(int(p.get("totalForcedMoves", 0)) for p in parts),
            "buriedDiamondExposedReads": sum(int(p.get("buriedDiamondExposedReads", 0)) for p in parts),
            "buriedStoneHiddenReads": sum(int(p.get("buriedStoneHiddenReads", 0)) for p in parts),
            "kickCount": len(kicks),
            "kicks": kicks[:50],
            "unexpectedDisconnectCount": len(disconnects),
            "unexpectedDisconnects": disconnects[:50],
            "clientErrorCount": len(client_errors),
            "clientErrors": client_errors[:50],
            "decodeErrorCount": len(decode_errors),
            "decodeErrors": decode_errors[:50],
        }
        if stderr_sample:
            agg["stderrSample"] = stderr_sample[:20]
        return agg


def inspect_server_log(log_text: str) -> dict:
    """Scan server latest.log for branding, ERROR lines, exceptions, and movement warnings."""
    lines = log_text.splitlines()
    errors: list[str] = []
    exceptions: list[str] = []
    moved_quickly: list[str] = []
    moved_wrongly: list[str] = []
    paper_branding_lines: list[str] = []
    lost_connections: list[str] = []

    for line in lines:
        if " ERROR]" in line or "/ERROR]:" in line:
            errors.append(line[-260:])
        if "Exception" in line or "AssertionError" in line or line.lstrip().startswith("at "):
            if len(exceptions) < 40:
                exceptions.append(line[-260:])
        if "moved too quickly!" in line:
            moved_quickly.append(line[-220:])
        if "moved wrongly!" in line:
            moved_wrongly.append(line[-220:])
        if "lost connection:" in line and "lost connection: Disconnected" not in line:
            lost_connections.append(line[-240:])
        if "Loading " in line or "This server is running " in line or "papermc.io/downloads" in line:
            if "Paper" in line or "papermc.io/downloads" in line:
                paper_branding_lines.append(line[-240:])

    return {
        "hasLoadingUlyx": f"Loading UlyxSpigot {VERSION}" in log_text,
        "hasRunningUlyx": f"This server is running UlyxSpigot version {VERSION}" in log_text,
        "paperBrandingLeaks": paper_branding_lines,
        "errorCount": len(errors),
        "errors": errors[:25],
        "exceptionLineCount": len(exceptions),
        "exceptionSample": exceptions[:25],
        "movedTooQuicklyCount": len(moved_quickly),
        "movedTooQuicklySample": moved_quickly[:15],
        "movedWronglyCount": len(moved_wrongly),
        "movedWronglySample": moved_wrongly[:15],
        "abnormalLostConnectionCount": len(lost_connections),
        "abnormalLostConnections": lost_connections[:25],
    }


def extract_json_markers(log_text: str, marker: str) -> list[dict]:
    found: list[dict] = []
    token = marker + " "
    for line in log_text.splitlines():
        idx = line.find(token)
        if idx != -1:
            raw = line[idx + len(token) :].strip()
            try:
                found.append(json.loads(raw))
            except json.JSONDecodeError:
                pass
    return found


class LocalServerBackend:
    def __init__(self, folder: Path, jvm_xmx: str = "2560m"):
        self.folder = folder
        self.log_lines: list[str] = []
        self._lock = threading.Lock()
        cmd = [
            "java",
            "-Xms512m",
            f"-Xmx{jvm_xmx}",
            "-XX:+UseG1GC",
            "-XX:ParallelGCThreads=2",
            "-XX:ConcGCThreads=1",
            "-Dulyx.benchProbe=true",
            "-Dulyxspigot.metrics.test=true",
            "-jar",
            "server.jar",
            "--nogui",
        ]
        self.proc = subprocess.Popen(
            cmd,
            cwd=folder,
            stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            text=True,
            bufsize=1,
        )
        self._reader = threading.Thread(target=self._pump, daemon=True)
        self._reader.start()

    def _pump(self) -> None:
        assert self.proc.stdout is not None
        for line in self.proc.stdout:
            with self._lock:
                self.log_lines.append(line.rstrip("\r\n"))

    def read_log(self) -> str:
        with self._lock:
            return "\n".join(self.log_lines)

    def send_command(self, command: str) -> None:
        if self.proc.poll() is None and self.proc.stdin is not None:
            self.proc.stdin.write(command + "\n")
            self.proc.stdin.flush()

    def is_alive(self) -> bool:
        return self.proc.poll() is None

    def stop(self) -> None:
        if self.proc.poll() is None:
            try:
                self.send_command("stop")
                self.proc.wait(timeout=45)
            except Exception:
                self.proc.kill()
                self.proc.wait(timeout=10)


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


class KingHostClient:
    """Pterodactyl Client API wrapper for KingHost with strict redaction and POST /command."""

    def __init__(self, server_id: str, token: str):
        register_secret(token)
        register_secret(server_id)
        self.base = "https://game.kinghost.vn/api/client/servers/" + urllib.parse.quote(server_id, safe="")
        self.token = token
        self.user_agent = f"UlyxSpigot/{VERSION} (GitHub Actions; S28 Mineflayer isolated benchmark)"

    def api(self, path: str = "", data=None, method: str | None = None, raw: bool = False, timeout: int = 60):
        attempts = 3 if method in (None, "GET") else 1
        for attempt in range(attempts):
            try:
                return self._request(path, data, method, raw, timeout)
            except (urllib.error.URLError, TimeoutError) as err:
                if attempt + 1 >= attempts:
                    raise RuntimeError(
                        redact(f"KingHost API {path.split('?')[0]} failed: {type(err).__name__}")
                    ) from None
                time.sleep(1 + attempt)

    def _request(self, path: str, data, method: str | None, raw: bool, timeout: int):
        headers = {
            "User-Agent": self.user_agent,
            "Accept": "application/json",
            "Authorization": "Bearer " + self.token,
        }
        body = data
        if isinstance(data, dict):
            body = json.dumps(data).encode("utf-8")
            headers["Content-Type"] = "application/json"
        elif isinstance(data, str):
            body = data.encode("utf-8")
        elif isinstance(data, bytes):
            headers["Content-Type"] = "application/octet-stream"
        req = urllib.request.Request(self.base + path, data=body, headers=headers, method=method)
        try:
            with urllib.request.build_opener(NoRedirect).open(req, timeout=timeout) as resp:
                payload = resp.read()
        except urllib.error.HTTPError as err:
            detail = redact(err.read(240).decode("utf-8", "replace"))
            raise RuntimeError(f"KingHost API {path.split('?')[0]} failed: HTTP {err.code}: {detail}") from None
        if raw:
            return payload
        if not payload:
            return None
        try:
            return json.loads(payload.decode("utf-8"))
        except (UnicodeDecodeError, json.JSONDecodeError):
            return payload.decode("utf-8", "replace")

    def server(self) -> dict:
        return self.api("")["server"]

    def state(self) -> str:
        return str(self.api("/resources")["resources"]["state"])

    def names(self, directory: str = "/") -> list[str]:
        data = self.api("/files/list?per_page=100&directory=" + urllib.parse.quote(directory, safe="/"))
        entries = data.get("entries", {}).get("data", []) if isinstance(data, dict) else []
        return [str(e["name"]) for e in entries if isinstance(e, dict) and "name" in e]

    def file_exists(self, rel_path: str) -> bool:
        parts = rel_path.strip("/").split("/")
        if len(parts) == 1:
            return parts[0] in self.names("/")
        parent = "/".join(parts[:-1])
        top = parts[0]
        if top not in self.names("/"):
            return False
        return parts[-1] in self.names("/" + parent)

    def create_folder(self, root: str, name: str) -> None:
        self.api("/files/create-folder", {"root": root, "name": name}, "POST")

    def read_file(self, path: str) -> bytes:
        return self.api("/files/contents?file=" + urllib.parse.quote("/" + path.lstrip("/"), safe="/"), raw=True, timeout=180)

    def write_file(self, path: str, data: bytes) -> None:
        self.api("/files/write?file=" + urllib.parse.quote("/" + path.lstrip("/"), safe="/"), data, "POST")

    def fingerprint(self, path: str) -> str:
        data = self.api("/files/fingerprint?file=/" + urllib.parse.quote(path.lstrip("/"), safe="/") + "&algorithm=sha256")
        return str(data["fingerprint"]).lower()

    def delete(self, paths: list[str], root: str = "/") -> None:
        self.api("/files/delete", {"root": root, "files": list(paths)}, "POST")

    def power(self, action: str) -> None:
        self.api("/power", {"action": action}, "POST")

    def command(self, cmd: str) -> None:
        self.api("/command", {"command": cmd}, "POST")

    def upload_file(self, filename: str, data: bytes, directory: str = "/") -> None:
        info = self.api("/files/upload")
        url = info.get("url") if isinstance(info, dict) else None
        if not url:
            raise RuntimeError("KingHost upload URL was not returned")
        parsed = urllib.parse.urlsplit(url)
        if (
            parsed.scheme != "https"
            or not parsed.hostname
            or not parsed.hostname.endswith(".kinghost.vn")
            or parsed.path != "/upload/file"
        ):
            raise RuntimeError("Refusing unexpected KingHost upload URL")
        boundary = secrets.token_hex(20)
        body = (
            f"--{boundary}\r\n"
            f'Content-Disposition: form-data; name="files"; filename="{filename}"\r\n'
            "Content-Type: application/octet-stream\r\n\r\n"
        ).encode("utf-8") + data + f"\r\n--{boundary}--\r\n".encode("utf-8")
        dir_param = urllib.parse.quote(directory, safe="")
        req = urllib.request.Request(
            f"{url}&directory={dir_param}",
            data=body,
            headers={"Content-Type": f"multipart/form-data; boundary={boundary}", "User-Agent": self.user_agent},
            method="POST",
        )
        try:
            with urllib.request.build_opener(NoRedirect).open(req, timeout=350) as resp:
                resp.read()
        except urllib.error.HTTPError as err:
            detail = redact(err.read(240).decode("utf-8", "replace"))
            raise RuntimeError(f"KingHost upload failed for {filename}: HTTP {err.code}: {detail}") from None
        rel_path = filename if directory == "/" else f"{directory.strip('/')}/{filename}"
        expected = sha256_bytes(data)
        actual = self.fingerprint(rel_path)
        if actual != expected:
            raise RuntimeError(f"Uploaded file fingerprint mismatch on {rel_path}: expected {expected}, got {actual}")


class KingHostServerBackend:
    def __init__(self, client: KingHostClient):
        self.client = client

    def read_log(self) -> str:
        try:
            return self.client.read_file("logs/latest.log").decode("utf-8", "replace")
        except Exception:
            return ""

    def send_command(self, command: str) -> None:
        self.client.command(command)

    def is_alive(self) -> bool:
        return self.client.state() != "offline"


def wait_for_kinghost_state(client: KingHostClient, wanted: str, timeout: float) -> bool:
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        if client.state() == wanted:
            return True
        time.sleep(2.0)
    return client.state() == wanted


def stop_kinghost_server(client: KingHostClient) -> None:
    if client.state() == "offline":
        return
    client.power("stop")
    if wait_for_kinghost_state(client, "offline", 90.0):
        return
    client.power("kill")
    if not wait_for_kinghost_state(client, "offline", 45.0):
        raise RuntimeError("KingHost server did not reach offline state")


def wait_for_marker(backend, marker: str, prev_count: int, timeout: float, poll_sec: float = 1.0) -> dict:
    deadline = time.monotonic() + timeout
    last_log = ""
    while time.monotonic() < deadline:
        last_log = backend.read_log()
        items = extract_json_markers(last_log, marker)
        if len(items) > prev_count:
            return items[-1]
        if not backend.is_alive():
            break
        time.sleep(poll_sec)
    tail = "\n".join(last_log.splitlines()[-35:])
    raise RuntimeError(f"Timed out waiting for marker {marker} (had {prev_count}). Log tail:\n{redact(tail)}")


def wait_for_log_substring(backend, substring: str, timeout: float, poll_sec: float = 1.0) -> str:
    deadline = time.monotonic() + timeout
    last_log = ""
    while time.monotonic() < deadline:
        last_log = backend.read_log()
        if substring in last_log:
            return last_log
        if not backend.is_alive():
            break
        time.sleep(poll_sec)
    tail = "\n".join(last_log.splitlines()[-35:])
    raise RuntimeError(f"Timed out waiting for '{substring}'. Log tail:\n{redact(tail)}")


def execute_four_phases(
    backend,
    bot_dir: Path,
    host: str,
    port: int,
    bots: int,
    profile: str,
    abba_full: bool = True,
    poll_sec: float = 1.0,
) -> dict:
    """Run Warmup + Phase 1 (Crowded Physics) + Phase 2 (Crowded + Heavy Farm) + Phase 3 (Chunk Dash) + Phase 4 (Torture)."""
    wait_for_log_substring(backend, "Done (", timeout=240.0, poll_sec=poll_sec)
    ready_info = wait_for_marker(backend, "ULYXBENCH_READY", 0, timeout=90.0, poll_sec=poll_sec)
    log(f"[{profile}] Arena & heavy farm ready: floorY={ready_info.get('floorY')} pistons={ready_info.get('pistons')} hoppers={ready_info.get('hoppers')} furnaces={ready_info.get('furnaces')}")

    # Dispatch /version once so runtime branding is present in logs/latest.log
    backend.send_command("version")

    swarm = MultiSwarmController(bot_dir, host=host, port=port, bots=bots, max_shards=4)
    windows: list[dict] = []
    verify_info: dict = {}
    try:
        spawn_ev = swarm.wait_for_all_spawned(timeout=150.0)
        log(
            f"[{profile}] Swarm spawned across {spawn_ev.get('shards')} Node workers: "
            f"{spawn_ev.get('spawned')}/{bots} active={spawn_ev.get('active')} "
            f"physicsVerified={spawn_ev.get('physicsEnabledVerified')} in {spawn_ev.get('joinDurationMs')}ms"
        )
        if spawn_ev.get("spawned") != bots or spawn_ev.get("active") != bots:
            raise RuntimeError(f"[{profile}] Not all bots spawned cleanly: {spawn_ev}")

        # Start crowded physics inside chunk (0, 0)
        swarm.set_mode("crowded_physics")

        def run_window_cmd(cmd: str, label: str, ticks: int) -> dict:
            before = len(extract_json_markers(backend.read_log(), "ULYXBENCH_WINDOW_DONE"))
            backend.send_command(cmd)
            timeout_s = max(90.0, (ticks / 20.0) * 4.5 + 45.0)
            res = wait_for_marker(backend, "ULYXBENCH_WINDOW_DONE", before, timeout=timeout_s, poll_sec=poll_sec)
            log(
                f"[{profile}] Window {label}: mspt={res.get('msptAvg')} p95={res.get('p95')} p99={res.get('p99')} "
                f">50ms={res.get('ticksOver50ms')} tps={res.get('tps')} gc={res.get('gcTimeMs')}ms "
                f"push/pull/obs={res.get('pistonExtends')}/{res.get('pistonRetracts')}/{res.get('observerPulses')} "
                f"emeralds={res.get('conservedEmeralds')}/{res.get('expectedEmeralds')}"
            )
            return res

        # JVM Warmup (120 ticks)
        run_window_cmd("ulyxbench run_window warmup 120 false", "warmup", 120)

        # Phase 1 & Phase 2: Crowded Physics (360t) + Crowded Physics & Heavy Farm (360t)
        schedule = (
            [("phase1_walk_1", 360, False), ("phase2_farm_1", 360, True), ("phase1_walk_2", 360, False), ("phase2_farm_2", 360, True)]
            if abba_full
            else [("phase1_walk_1", 360, False), ("phase2_farm_1", 360, True)]
        )
        for label, ticks, farm in schedule:
            w = run_window_cmd(f"ulyxbench run_window {label} {ticks} {str(farm).lower()}", label, ticks)
            windows.append(w)

        # Phase 3: Open arena walls first so clients receive AIR updates, then Chunk Loading & Velocity Dash (300 ticks)
        before_arena = len(extract_json_markers(backend.read_log(), "ULYXBENCH_ARENA"))
        backend.send_command("ulyxbench open_arena")
        wait_for_marker(backend, "ULYXBENCH_ARENA", before_arena, timeout=30.0, poll_sec=poll_sec)
        time.sleep(0.8)
        swarm.set_mode("chunk_dash")
        dash_w = run_window_cmd("ulyxbench dash phase3_chunk_dash 300", "phase3_chunk_dash", 300)
        windows.append(dash_w)

        # Phase 4: Option & Packet Torture Check (120 ticks)
        swarm.set_mode("torture_packets")
        torture_w = run_window_cmd("ulyxbench run_window phase4_torture 120 false", "phase4_torture", 120)
        windows.append(torture_w)

        swarm.set_mode("idle")
        before_v = len(extract_json_markers(backend.read_log(), "ULYXBENCH_VERIFY"))
        backend.send_command("ulyxbench verify")
        verify_info = wait_for_marker(backend, "ULYXBENCH_VERIFY", before_v, timeout=45.0, poll_sec=poll_sec)
    finally:
        swarm_summary = swarm.quit_and_collect()

    log_audit = inspect_server_log(backend.read_log())
    failures = evaluate_profile_invariants(profile, bots, windows, verify_info, swarm_summary, log_audit)
    return {
        "profile": profile,
        "ready": ready_info,
        "windows": windows,
        "verify": verify_info,
        "swarm": swarm_summary,
        "logAudit": log_audit,
        "passed": len(failures) == 0,
        "failures": failures,
    }


def evaluate_profile_invariants(
    profile: str,
    requested_bots: int,
    windows: list[dict],
    verify_info: dict,
    swarm_summary: dict,
    log_audit: dict,
) -> list[str]:
    failures: list[str] = []
    if swarm_summary.get("spawnedBots") != requested_bots:
        failures.append(f"spawnedBots={swarm_summary.get('spawnedBots')} != {requested_bots}")
    if swarm_summary.get("activeBots") != requested_bots:
        failures.append(f"activeBotsAtEnd={swarm_summary.get('activeBots')} != {requested_bots}")
    if swarm_summary.get("physicsEnabledVerified") != requested_bots:
        failures.append(f"physicsEnabledVerified={swarm_summary.get('physicsEnabledVerified')} != {requested_bots}")
    if swarm_summary.get("kickCount", 0) > 0:
        failures.append(f"unexpected bot kicks: {swarm_summary.get('kicks')}")
    if swarm_summary.get("unexpectedDisconnectCount", 0) > 0:
        failures.append(f"unexpected bot disconnects: {swarm_summary.get('unexpectedDisconnects')}")
    if swarm_summary.get("decodeErrorCount", 0) > 0:
        failures.append(f"protodef/prismarine-chunk decode errors: {swarm_summary.get('decodeErrors')}")
    if swarm_summary.get("uniqueChunksVisitedBySwarm", 0) < 12:
        failures.append(f"swarm did not cross enough chunk borders: uniqueChunks={swarm_summary.get('uniqueChunksVisitedBySwarm')}")

    if profile in ("antixray_hide", "antixray_obfuscate"):
        if swarm_summary.get("buriedDiamondExposedReads", 0) > 0:
            failures.append(
                f"Anti-Xray ({profile}) leaked buried vault diamond_ore in raw chunk packet "
                f"({swarm_summary.get('buriedDiamondExposedReads')} exposed reads)"
            )

    for w in windows:
        lbl = w.get("label", "?")
        if w.get("displacedPistonBlocks", 0) != 0:
            failures.append(f"{lbl}: displacedPistonBlocks={w.get('displacedPistonBlocks')}")
        if w.get("stuckExtendedPistons", 0) != 0:
            failures.append(f"{lbl}: stuckExtendedPistons={w.get('stuckExtendedPistons')}")
        if w.get("stuckPoweredObservers", 0) != 0:
            failures.append(f"{lbl}: stuckPoweredObservers={w.get('stuckPoweredObservers')}")
        if w.get("conservedEmeralds") != w.get("expectedEmeralds"):
            failures.append(f"{lbl}: hopper emerald mismatch {w.get('conservedEmeralds')}/{w.get('expectedEmeralds')}")
        if w.get("conservedCobblestone") != w.get("expectedCobblestone"):
            failures.append(f"{lbl}: barrel cobblestone mismatch {w.get('conservedCobblestone')}/{w.get('expectedCobblestone')}")
        if w.get("conservedIronTotal") != w.get("expectedIronTotal"):
            failures.append(f"{lbl}: furnace iron conservation mismatch {w.get('conservedIronTotal')}/{w.get('expectedIronTotal')}")
        if lbl.startswith("phase2_farm_") and w.get("ticks") == 360:
            if w.get("pistonExtends") != 3840 or w.get("pistonRetracts") != 3840:
                failures.append(
                    f"{lbl}: expected 3840/3840 piston extends/retracts, got {w.get('pistonExtends')}/{w.get('pistonRetracts')}"
                )
            if w.get("observerPulses") != 7680:
                failures.append(f"{lbl}: expected 7680 observer pulses, got {w.get('observerPulses')}")

    if verify_info.get("producedIronIngots", 0) <= 0:
        failures.append("64 furnaces produced 0 iron ingots across entire benchmark run")
    if log_audit.get("errorCount", 0) > 0:
        failures.append(f"server latest.log contains ERROR lines: {log_audit.get('errors')[:3]}")
    if log_audit.get("paperBrandingLeaks"):
        failures.append(f"unexpected Paper branding in startup/version output: {log_audit.get('paperBrandingLeaks')}")
    if log_audit.get("movedTooQuicklyCount", 0) > 5:
        failures.append(f"excessive 'moved too quickly!' warnings ({log_audit.get('movedTooQuicklyCount')})")
    if log_audit.get("movedWronglyCount", 0) > 25:
        failures.append(f"excessive 'moved wrongly!' warnings ({log_audit.get('movedWronglyCount')})")

    return failures


def run_local_diagnostic_bug_audit(
    base_dir: Path,
    jar_path: Path,
    probe_jar: Path,
    bot_dir: Path,
) -> dict:
    """Run an isolated diagnostic probe specifically exercising UlyxRedstoneLimiter & experimental movement flags."""
    folder = base_dir / "diagnostic_bug_audit"
    (folder / "plugins").mkdir(parents=True, exist_ok=True)
    (folder / "config").mkdir(parents=True, exist_ok=True)
    (folder / "ulyxspigot").mkdir(parents=True, exist_ok=True)
    shutil.copyfile(probe_jar, folder / "plugins/UlyxBenchProbe.jar")
    shutil.copyfile(jar_path, folder / "server.jar")
    if (REPO_ROOT / "smoke/cache").is_dir():
        shutil.copytree(REPO_ROOT / "smoke/cache", folder / "cache")
    (folder / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    port = allocate_free_port()
    (folder / "server.properties").write_text(
        build_server_properties("ulyxbench-diag", "127.0.0.1", port, max_players=40),
        encoding="utf-8",
    )
    (folder / "bukkit.yml").write_bytes(build_bukkit_yml())
    ulyx_cfg, paper_global, paper_world = build_profile_configs("diagnostic_limiter_and_movement")
    (folder / "ulyxspigot/ulyxspigot.yml").write_text(yaml.safe_dump(ulyx_cfg, sort_keys=False), encoding="utf-8")
    (folder / "config/paper-global.yml").write_text(yaml.safe_dump(paper_global, sort_keys=False), encoding="utf-8")
    (folder / "config/paper-world-defaults.yml").write_text(yaml.safe_dump(paper_world, sort_keys=False), encoding="utf-8")

    backend = LocalServerBackend(folder, jvm_xmx="1536m")
    discovered_bugs: list[dict] = []
    repro_data: dict = {}
    swarm_check: dict = {}
    try:
        wait_for_log_substring(backend, "Done (", timeout=180.0, poll_sec=0.5)
        wait_for_marker(backend, "ULYXBENCH_READY", 0, timeout=60.0, poll_sec=0.5)

        # 1. Test isolated 4-unit rig under limiters.redstone.enabled=true (maxObserverPerTick=2, maxPistonPerTick=2)
        backend.send_command("ulyxbench repro_limiter")
        repro_data = wait_for_marker(backend, "ULYXBENCH_LIMITER_REPRO", 0, timeout=30.0, poll_sec=0.5)
        log(f"[diagnostic_bug_audit] Limiter repro result: {json.dumps(repro_data)}")

        if repro_data.get("stillBrickedObserversAfterRetry", 0) > 0:
            discovered_bugs.append(
                {
                    "id": "BUG-ULYX-OBSERVER-LIMITER-BRICK",
                    "severity": "HIGH",
                    "location": "paper-server/patches/sources/net/minecraft/world/level/block/ObserverBlock.java.patch:10-33 (ObserverBlock.java:51-69)",
                    "summary": (
                        "When limiters.redstone.enabled=true and UlyxRedstoneLimiter.tryAcquireObserver(level) returns false "
                        "during an already-powered observer's scheduled turn-off tick (POWERED=true -> false), ObserverBlock#tick "
                        "skips clearing POWERED and does not reschedule scheduleTick(pos, this, 2). Because updateShape() checks "
                        "!state.getValue(POWERED), the observer stays permanently bricked at POWERED=true (signal 15) forever."
                    ),
                    "liveEvidence": repro_data,
                }
            )
        if repro_data.get("stuckUnpoweredExtendedPistons", 0) > 0 or repro_data.get("displacedBlocksOnUnpoweredRig", 0) > 0:
            discovered_bugs.append(
                {
                    "id": "BUG-ULYX-PISTON-LIMITER-DESYNC",
                    "severity": "HIGH",
                    "location": "paper-server/patches/sources/net/minecraft/world/level/block/piston/PistonBaseBlock.java.patch:21-27 (PistonBaseBlock.java:173-179)",
                    "summary": (
                        "When limiters.redstone.enabled=true and UlyxRedstoneLimiter.tryAcquirePiston(level) returns false inside "
                        "PistonBaseBlock#triggerEvent for a queued retraction (eventId 1 or 2), the retraction block event is dropped "
                        "after power is already OFF, leaving sticky pistons permanently stuck EXTENDED=true while unpowered and "
                        "leaving pushed blocks displaced from their rest coordinates."
                    ),
                    "liveEvidence": repro_data,
                }
            )

        # 2. Connect 12 bots & run a rapid chunk-border dash with reducePlayerChunkSourceUpdates=true + optimisePlayerMovement=true
        swarm = SwarmController(bot_dir, host="127.0.0.1", port=port, bots=12, join_delay_ms=60)
        try:
            swarm.wait_for_event("all_spawned", timeout=60.0)
            before_arena = len(extract_json_markers(backend.read_log(), "ULYXBENCH_ARENA"))
            backend.send_command("ulyxbench open_arena")
            wait_for_marker(backend, "ULYXBENCH_ARENA", before_arena, timeout=30.0, poll_sec=0.5)
            time.sleep(0.6)
            swarm.set_mode("chunk_dash")
            backend.send_command("ulyxbench dash diag_movement_dash 180")
            dash_res = wait_for_marker(backend, "ULYXBENCH_WINDOW_DONE", 0, timeout=45.0, poll_sec=0.5)
        finally:
            swarm_check = swarm.quit_and_collect()
        swarm_check["dashWindow"] = dash_res
    finally:
        backend.stop()
        shutil.rmtree(folder, ignore_errors=True)

    return {
        "limiterRepro": repro_data,
        "experimentalMovementCheck": swarm_check,
        "discoveredBugs": discovered_bugs,
    }


def run_local_suite(jar_path: Path, bots: int, profiles: list[str], run_bug_audit: bool) -> dict:
    with tempfile.TemporaryDirectory(prefix="ulyx-mineflayer-") as tmp:
        base = Path(tmp)
        probe_jar = compile_bench_probe(base)
        bot_dir = prepare_bot_runner(base)
        resolved_versions = json.loads((bot_dir / "resolved-versions.json").read_text(encoding="utf-8"))

        profile_results: list[dict] = []
        for idx, profile in enumerate(profiles):
            folder = base / f"run_{idx}_{profile}"
            (folder / "plugins").mkdir(parents=True, exist_ok=True)
            (folder / "config").mkdir(parents=True, exist_ok=True)
            (folder / "ulyxspigot").mkdir(parents=True, exist_ok=True)
            shutil.copyfile(probe_jar, folder / "plugins/UlyxBenchProbe.jar")
            shutil.copyfile(jar_path, folder / "server.jar")
            if (REPO_ROOT / "smoke/cache").is_dir():
                shutil.copytree(REPO_ROOT / "smoke/cache", folder / "cache")
            (folder / "eula.txt").write_text("eula=true\n", encoding="utf-8")

            port = allocate_free_port()
            level_name = f"ulyxbench-{profile}"
            (folder / "server.properties").write_text(
                build_server_properties(level_name, "127.0.0.1", port, max_players=max(120, bots + 20)),
                encoding="utf-8",
            )
            (folder / "bukkit.yml").write_bytes(build_bukkit_yml())

            ulyx_cfg, paper_global, paper_world = build_profile_configs(profile)
            (folder / "ulyxspigot/ulyxspigot.yml").write_text(
                yaml.safe_dump(ulyx_cfg, sort_keys=False), encoding="utf-8"
            )
            (folder / "config/paper-global.yml").write_text(
                yaml.safe_dump(paper_global, sort_keys=False), encoding="utf-8"
            )
            (folder / "config/paper-world-defaults.yml").write_text(
                yaml.safe_dump(paper_world, sort_keys=False), encoding="utf-8"
            )

            abba_full = profile in ("baseline", "optimized_all")
            log(f"=== Starting LOCAL profile '{profile}' on 127.0.0.1:{port} with {bots} physics bots (ABBA={abba_full}) ===")
            backend = LocalServerBackend(folder)
            try:
                res = execute_four_phases(
                    backend=backend,
                    bot_dir=bot_dir,
                    host="127.0.0.1",
                    port=port,
                    bots=bots,
                    profile=profile,
                    abba_full=abba_full,
                    poll_sec=0.5,
                )
                profile_results.append(res)
            finally:
                backend.stop()
                shutil.rmtree(folder, ignore_errors=True)

        diagnostic = run_local_diagnostic_bug_audit(base, jar_path, probe_jar, bot_dir) if run_bug_audit else {}

    all_passed = all(p["passed"] for p in profile_results)
    return {
        "target": "local",
        "version": VERSION,
        "jarSha256": sha256_bytes(jar_path.read_bytes()),
        "jarBytes": jar_path.stat().st_size,
        "bots": bots,
        "mineflayerStack": resolved_versions,
        "profiles": profile_results,
        "diagnosticAudit": diagnostic,
        "allProfilesPassed": all_passed,
    }


def run_kinghost_suite(jar_path: Path, bots: int, profiles: list[str], run_id: str) -> dict:
    token = os.environ.get("KINGHOST_API_TOKEN", "").strip()
    server_id = os.environ.get("KINGHOST_SERVER_ID", "").strip()
    missing = [k for k, v in (("KINGHOST_API_TOKEN", token), ("KINGHOST_SERVER_ID", server_id)) if not v]
    if missing:
        raise RuntimeError("Missing required KingHost secret(s): " + ", ".join(missing))

    register_secret(token)
    register_secret(server_id)

    jar_bytes = jar_path.read_bytes()
    jar_sha = sha256_bytes(jar_bytes)
    level_name = "ulyxbench-" + safe_component(run_id)
    world_dirs = [level_name, f"{level_name}_nether", f"{level_name}_the_end"]

    with tempfile.TemporaryDirectory(prefix="ulyx-kh-bench-") as tmp:
        base = Path(tmp)
        probe_jar = compile_bench_probe(base)
        probe_bytes = probe_jar.read_bytes()
        bot_dir = prepare_bot_runner(base)
        resolved_versions = json.loads((bot_dir / "resolved-versions.json").read_text(encoding="utf-8"))

        client = KingHostClient(server_id, token)
        server_info = client.server()
        allocation = server_info.get("allocation") or {}
        alloc_ip = str(allocation.get("ip") or "").strip()
        alloc_port = int(allocation.get("port") or 25565)
        if not alloc_ip:
            raise RuntimeError("KingHost server allocation IP is missing")

        initial_state = client.state()
        log(f"KingHost preflight: initial_state={initial_state} port={alloc_port} test_world={level_name}")
        if initial_state != "offline":
            log(f"KingHost server is currently '{initial_state}'; stopping cleanly to 'offline' before snapshotting configs")
            stop_kinghost_server(client)

        root_entries = client.names("/")
        if any(d in root_entries for d in world_dirs):
            raise RuntimeError(f"Temporary benchmark world already exists on KingHost: {level_name}")

        # Snapshot original config files in RAM with SHA-256 verification BEFORE modifying anything
        ram_snapshots: dict[str, tuple[bool, bytes | None, str | None]] = {}
        for cfg_path in KINGHOST_TRACKED_CONFIGS:
            if client.file_exists(cfg_path):
                raw = client.read_file(cfg_path)
                digest = sha256_bytes(raw)
                remote_fp = client.fingerprint(cfg_path)
                if remote_fp != digest:
                    raise RuntimeError(f"Pre-benchmark SHA-256 mismatch reading {cfg_path}")
                ram_snapshots[cfg_path] = (True, raw, digest)
                log(f"Snapshotted original {cfg_path} in RAM ({len(raw)} bytes, sha256={digest[:12]}...)")
            else:
                ram_snapshots[cfg_path] = (False, None, None)
                log(f"Recorded {cfg_path} as absent prior to benchmark")

        profile_results: list[dict] = []
        main_error: BaseException | None = None
        try:
            # Ensure directories exist for config & ulyxspigot & plugins
            current_root = client.names("/")
            for folder_name in ("plugins", "config", "ulyxspigot"):
                if folder_name not in current_root:
                    client.create_folder("/", folder_name)

            # Replace server.jar and leave new build in place as server.jar
            if "server.jar" in client.names("/"):
                client.delete(["server.jar"], root="/")
            client.upload_file("server.jar", jar_bytes, directory="/")
            log(f"Uploaded server.jar (sha256={jar_sha}, stays in place as server.jar)")

            # Upload temporary probe plugin
            if "UlyxBenchProbe.jar" in client.names("/plugins"):
                client.delete(["UlyxBenchProbe.jar"], root="/plugins")
            client.upload_file("UlyxBenchProbe.jar", probe_bytes, directory="/plugins")
            log("Uploaded temporary plugins/UlyxBenchProbe.jar")

            if "eula.txt" not in client.names("/") or b"eula=true" not in client.read_file("eula.txt"):
                client.write_file("eula.txt", b"eula=true\n")

            orig_props = ram_snapshots["server.properties"][1]
            bench_props = patch_properties_for_kinghost(orig_props, level_name, alloc_port)

            for profile in profiles:
                stop_kinghost_server(client)
                # Reset isolated benchmark world between profiles for identical clean seed/chunks
                existing_worlds = [d for d in world_dirs if d in client.names("/")]
                if existing_worlds:
                    client.delete(existing_worlds, root="/")

                ulyx_cfg, paper_global, paper_world = build_profile_configs(profile)
                client.write_file("server.properties", bench_props)
                client.write_file("bukkit.yml", build_bukkit_yml())
                client.write_file("config/paper-global.yml", yaml.safe_dump(paper_global, sort_keys=False).encode("utf-8"))
                client.write_file("config/paper-world-defaults.yml", yaml.safe_dump(paper_world, sort_keys=False).encode("utf-8"))
                client.write_file("ulyxspigot/ulyxspigot.yml", yaml.safe_dump(ulyx_cfg, sort_keys=False).encode("utf-8"))

                log(f"=== Starting KINGHOST profile '{profile}' on isolated world '{level_name}' with {bots} bots ===")
                client.power("start")
                kh_backend = KingHostServerBackend(client)
                abba_full = profile in ("baseline", "optimized_all")
                res = execute_four_phases(
                    backend=kh_backend,
                    bot_dir=bot_dir,
                    host=alloc_ip,
                    port=alloc_port,
                    bots=bots,
                    profile=profile,
                    abba_full=abba_full,
                    poll_sec=2.0,
                )
                profile_results.append(res)
                stop_kinghost_server(client)
        except BaseException as err:
            main_error = err
        finally:
            cleanup_errors: list[str] = []
            # 1. Stop server to offline FIRST so shutdown cannot overwrite restored configs
            try:
                stop_kinghost_server(client)
            except BaseException as err:
                cleanup_errors.append(f"stop_server: {redact(str(err))}")

            # 2. Delete temporary probe plugin plugins/UlyxBenchProbe.jar
            try:
                if "plugins" in client.names("/") and "UlyxBenchProbe.jar" in client.names("/plugins"):
                    client.delete(["UlyxBenchProbe.jar"], root="/plugins")
                    if "UlyxBenchProbe.jar" in client.names("/plugins"):
                        client.delete(["plugins/UlyxBenchProbe.jar"], root="/")
                if "plugins" in client.names("/") and "UlyxBenchProbe.jar" in client.names("/plugins"):
                    cleanup_errors.append("plugins/UlyxBenchProbe.jar still exists after delete")
                else:
                    log("Cleanup PASS: deleted temporary plugins/UlyxBenchProbe.jar")
            except BaseException as err:
                cleanup_errors.append(f"delete UlyxBenchProbe.jar: {redact(str(err))}")

            # 3. Delete all 3 temporary world folders (<world>, <world>_nether, <world>_the_end)
            try:
                remaining_worlds = [d for d in world_dirs if d in client.names("/")]
                if remaining_worlds:
                    client.delete(remaining_worlds, root="/")
                still_left = [d for d in world_dirs if d in client.names("/")]
                if still_left:
                    cleanup_errors.append(f"temporary world dirs remain: {', '.join(still_left)}")
                else:
                    log(f"Cleanup PASS: deleted temporary world directories {world_dirs}")
            except BaseException as err:
                cleanup_errors.append(f"delete temp worlds: {redact(str(err))}")

            # 4. Byte-for-byte restoration of EVERY tracked config file with SHA-256 verification
            for cfg_path in KINGHOST_TRACKED_CONFIGS:
                existed, orig_bytes, orig_sha = ram_snapshots[cfg_path]
                try:
                    if existed and orig_bytes is not None and orig_sha is not None:
                        client.write_file(cfg_path, orig_bytes)
                        restored_sha = client.fingerprint(cfg_path)
                        if restored_sha != orig_sha:
                            cleanup_errors.append(
                                f"SHA-256 mismatch restoring {cfg_path}: expected {orig_sha}, got {restored_sha}"
                            )
                        else:
                            log(f"Cleanup PASS: restored {cfg_path} byte-for-byte (sha256={orig_sha[:12]}...)")
                    elif not existed and client.file_exists(cfg_path):
                        parts = cfg_path.split("/")
                        if len(parts) == 1:
                            client.delete([parts[0]], root="/")
                        else:
                            client.delete([parts[-1]], root="/" + "/".join(parts[:-1]))
                        if client.file_exists(cfg_path):
                            cleanup_errors.append(f"could not remove newly created {cfg_path}")
                        else:
                            log(f"Cleanup PASS: removed temporary {cfg_path} (was absent before test)")
                except BaseException as err:
                    cleanup_errors.append(f"restore {cfg_path}: {redact(str(err))}")

            # 5. Confirm server is offline and server.jar matches built JAR
            try:
                final_state = client.state()
                if final_state != "offline":
                    cleanup_errors.append(f"final server state is '{final_state}', expected 'offline'")
                if client.fingerprint("server.jar") != jar_sha:
                    cleanup_errors.append("final server.jar SHA-256 differs from uploaded build")
            except BaseException as err:
                cleanup_errors.append(f"final state check: {redact(str(err))}")

            if cleanup_errors:
                err_msg = "KingHost mandatory cleanup encountered error(s): " + "; ".join(cleanup_errors)
                if main_error is not None:
                    raise RuntimeError(f"{redact(str(main_error))} | ALSO {err_msg}") from None
                raise RuntimeError(err_msg)

            if main_error is not None:
                raise main_error

    all_passed = all(p["passed"] for p in profile_results)
    return {
        "target": "kinghost",
        "version": VERSION,
        "jarSha256": jar_sha,
        "jarBytes": len(jar_bytes),
        "bots": bots,
        "isolatedWorld": level_name,
        "cleanupVerified": True,
        "configsRestoredByteForByte": list(KINGHOST_TRACKED_CONFIGS),
        "finalServerState": "offline",
        "mineflayerStack": resolved_versions,
        "profiles": profile_results,
        "allProfilesPassed": all_passed,
    }


def render_markdown_report(summary: dict) -> str:
    lines = [
        f"# UlyxSpigot {summary.get('version')} — Mineflayer Physics & Heavy Farm Stress Report",
        "",
        f"- **Target**: `{summary.get('target')}`",
        f"- **Bots**: `{summary.get('bots')}` (`physicsEnabled: true`)",
        f"- **JAR SHA-256**: `{summary.get('jarSha256')}` (`{summary.get('jarBytes')}` bytes)",
        f"- **Mineflayer Stack**: `{json.dumps(summary.get('mineflayerStack', {}))}`",
        f"- **All Main Profiles Passed**: `{summary.get('allProfilesPassed')}`",
        "",
        "## Window Metrics by Profile",
        "",
        "| Profile | Window | Ticks | Avg MSPT | p95 | p99 | >50ms | TPS | GC (ms) | Push/Pull/Obs | Emeralds | Chunks |",
        "|---|---|---:|---:|---:|---:|---:|---:|---:|---|---:|---:|",
    ]
    for prof in summary.get("profiles", []):
        pname = prof.get("profile")
        for w in prof.get("windows", []):
            ppo = f"{w.get('pistonExtends')}/{w.get('pistonRetracts')}/{w.get('observerPulses')}"
            em = f"{w.get('conservedEmeralds')}/{w.get('expectedEmeralds')}"
            lines.append(
                f"| `{pname}` | `{w.get('label')}` | {w.get('ticks')} | {w.get('msptAvg')} | "
                f"{w.get('p95')} | {w.get('p99')} | {w.get('ticksOver50ms')} | {w.get('tps')} | "
                f"{w.get('gcTimeMs')} | {ppo} | {em} | {w.get('loadedChunksEnd')} |"
            )

    lines.extend(["", "## Swarm & Packet Torture Summary", ""])
    lines.append("| Profile | Spawned/Active | PhysicsTicks | Distance (blks) | Unique Chunks | Chunk Decode Reads | Kicks | Disconnects | Decode Errors | Log Errors |")
    lines.append("|---|---|---:|---:|---:|---:|---:|---:|---:|---:|")
    for prof in summary.get("profiles", []):
        sw = prof.get("swarm", {})
        la = prof.get("logAudit", {})
        lines.append(
            f"| `{prof.get('profile')}` | {sw.get('spawnedBots')}/{sw.get('activeBots')} | "
            f"{sw.get('totalPhysicsTicks')} | {sw.get('totalDistanceBlocks')} | "
            f"{sw.get('uniqueChunksVisitedBySwarm')} | {sw.get('totalChunkPaletteReads')} | "
            f"{sw.get('kickCount')} | {sw.get('unexpectedDisconnectCount')} | "
            f"{sw.get('decodeErrorCount')} | {la.get('errorCount')} |"
        )

    diag = summary.get("diagnosticAudit") or {}
    bugs = diag.get("discoveredBugs") or []
    if bugs:
        lines.extend(["", "## Discovered Server Bugs (Diagnostic Audit)", ""])
        for bug in bugs:
            lines.append(f"- **`{bug.get('id')}`** ({bug.get('severity')}) at `{bug.get('location')}`: {bug.get('summary')}")
            lines.append(f"  - Live evidence: `{json.dumps(bug.get('liveEvidence'))}`")

    return redact("\n".join(lines) + "\n")


def emit_github_annotations(summary: dict) -> None:
    """Emit compact redacted ::notice annotations so CI summary metrics are inspectable via GraphQL CheckRun."""
    meta = {
        "target": summary.get("target"),
        "version": summary.get("version"),
        "jarSha256": summary.get("jarSha256"),
        "jarBytes": summary.get("jarBytes"),
        "bots": summary.get("bots"),
        "mineflayerStack": summary.get("mineflayerStack"),
        "allProfilesPassed": summary.get("allProfilesPassed"),
    }
    print(redact(f"::notice title=ULYX_META::{json.dumps(meta, separators=(',', ':'))}"), flush=True)
    for prof in summary.get("profiles", []):
        sw = prof.get("swarm", {})
        la = prof.get("logAudit", {})
        compact_prof = {
            "profile": prof.get("profile"),
            "passed": prof.get("passed"),
            "failures": prof.get("failures", [])[:8],
            "windows": [
                {
                    "l": w.get("label"),
                    "t": w.get("ticks"),
                    "p": w.get("onlinePlayers"),
                    "avg": w.get("msptAvg"),
                    "p95": w.get("p95"),
                    "p99": w.get("p99"),
                    "gt50": w.get("ticksOver50ms"),
                    "tps": w.get("tps"),
                    "gc": w.get("gcTimeMs"),
                    "ext": w.get("pistonExtends"),
                    "ret": w.get("pistonRetracts"),
                    "obs": w.get("observerPulses"),
                    "em": w.get("conservedEmeralds"),
                    "chk": w.get("loadedChunksEnd"),
                }
                for w in prof.get("windows", [])
            ],
            "swarm": {
                "shards": sw.get("shards"),
                "spawned": sw.get("spawnedBots"),
                "active": sw.get("activeBots"),
                "phys": sw.get("physicsEnabledVerified"),
                "ticks": sw.get("totalPhysicsTicks"),
                "dist": sw.get("totalDistanceBlocks"),
                "uChunks": sw.get("uniqueChunksVisitedBySwarm"),
                "cLoad": sw.get("totalChunksLoaded"),
                "cReads": sw.get("totalChunkPaletteReads"),
                "forced": sw.get("totalForcedMoves"),
                "diaExp": sw.get("buriedDiamondExposedReads"),
                "stnHid": sw.get("buriedStoneHiddenReads"),
                "kicks": sw.get("kickCount"),
                "disc": sw.get("unexpectedDisconnectCount"),
                "decErr": sw.get("decodeErrorCount"),
            },
            "log": {
                "brandOk": bool(la.get("hasLoadingUlyx") and la.get("hasRunningUlyx") and not la.get("paperBrandingLeaks")),
                "err": la.get("errorCount"),
                "fast": la.get("movedTooQuicklyCount"),
                "wrong": la.get("movedWronglyCount"),
                "lost": la.get("abnormalLostConnections", [])[:8],
            },
        }
        print(
            redact(f"::notice title=ULYX_PROF_{prof.get('profile')}::{json.dumps(compact_prof, separators=(',', ':'))}"),
            flush=True,
        )
    diag = summary.get("diagnosticAudit")
    if diag:
        print(redact(f"::notice title=ULYX_DIAG::{json.dumps(diag, separators=(',', ':'))}"), flush=True)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="UlyxSpigot Mineflayer 1.21.11 physics & heavy farm stress runner")
    parser.add_argument("--target", choices=["local", "kinghost"], default="local")
    parser.add_argument("--bots", type=int, default=50)
    parser.add_argument("--jar", default=str(DEFAULT_JAR))
    parser.add_argument("--profiles", default="baseline,optimized_all,antixray_hide,antixray_obfuscate")
    parser.add_argument("--confirm", default="")
    parser.add_argument("--run-id", default=os.environ.get("GITHUB_RUN_ID") or str(int(time.time())))
    parser.add_argument("--output-dir", default="")
    parser.add_argument("--skip-bug-audit", action="store_true")
    args = parser.parse_args(argv)

    if args.bots < 1 or args.bots > 120:
        parser.error("--bots must be between 1 and 120")

    if args.target == "kinghost" and args.confirm != "isolated-kinghost-bench":
        parser.error("--target kinghost requires --confirm isolated-kinghost-bench")

    jar_path = Path(args.jar).resolve()
    if not jar_path.is_file() or not zipfile.is_zipfile(jar_path):
        parser.error(f"Built UlyxSpigot JAR not found or invalid zip: {jar_path}")

    profiles = [p.strip() for p in args.profiles.split(",") if p.strip()]
    if args.target == "local":
        summary = run_local_suite(
            jar_path=jar_path,
            bots=args.bots,
            profiles=profiles,
            run_bug_audit=not args.skip_bug_audit,
        )
    else:
        summary = run_kinghost_suite(
            jar_path=jar_path,
            bots=args.bots,
            profiles=profiles,
            run_id=args.run_id,
        )

    out_dir = Path(args.output_dir) if args.output_dir else Path(tempfile.mkdtemp(prefix="ulyx-bench-out-"))
    out_dir.mkdir(parents=True, exist_ok=True)
    redacted_json = redact(json.dumps(summary, indent=2))
    (out_dir / "summary.json").write_text(redacted_json, encoding="utf-8")
    report_md = render_markdown_report(summary)
    (out_dir / "report.md").write_text(report_md, encoding="utf-8")

    log(f"Wrote benchmark results to {out_dir / 'summary.json'} and {out_dir / 'report.md'}")
    print(report_md, flush=True)

    if os.environ.get("GITHUB_ACTIONS") == "true":
        emit_github_annotations(summary)

    if not summary.get("allProfilesPassed"):
        for prof in summary.get("profiles", []):
            if not prof.get("passed"):
                log(f"FAILED profile '{prof.get('profile')}': {prof.get('failures')}")
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
