#!/usr/bin/env python3
"""Build-verified 4-combination hopper matrix benchmark & conservation runner (S18).

Runs on disposable temporary worlds after `python3 build.py`:
  1. Executes `tools-sv/integration/test_transfers.py` unmodified against the caller's `/tmp` EULA.
  2. Executes 4 cold-boot + restart conservation lifecycles (`M0_both_off`, `M1_throttle_only`,
     `M2_idle_backoff_only`, `M3_both_on`) verifying 8-tick transfer cooldown invariance under
     mid-cooldown drop-ins, full-target push throttling vs independent input polling,
     `InventoryMoveItemEvent` / `InventoryPickupItemEvent` / `HopperInventorySearchEvent`, and
     100% in-flight multi-hopper item conservation across server restart.
  3. Executes a warmed ABCD-DCBA interleaved benchmark measuring isolated `pushItemsTick` probe
     cost (`us/tick`, `ns/hopper`) and full-server MSPT (`mean`, `p50`, `p95`, `p99`, GC) across
     idle-open, idle-capped, full-target, and mixed 2,048-hopper banks, plus exact deterministic
     probe-count and boundary (`throttle=1` vs `2` vs `8`, `max-ticks=8` vs `40`) verification.
"""
from __future__ import annotations

import argparse
import datetime as dt
import hashlib
import json
import os
import platform
import shutil
import subprocess
import sys
import tempfile
import time
import zipfile
from pathlib import Path

import yaml

ROOT = Path(__file__).resolve().parents[3]
BENCH_DIR = Path(__file__).resolve().parent
VERSION = (ROOT / "VERSION").read_text(encoding="utf-8").strip()
SERVER_JAR = ROOT / f"UlyxSpigot-1.21.11-{VERSION}.jar"
_ROOT_TEMPLATE_YML = ROOT / "src/main/resources/configurations/ulyxspigot.yml"
TEMPLATE_YML = (
    _ROOT_TEMPLATE_YML
    if _ROOT_TEMPLATE_YML.is_file()
    else ROOT / "1.21.11/src/main/resources/configurations/ulyxspigot.yml"
)
INTEGRATION_SCRIPT = ROOT / "tools-sv/integration/test_transfers.py"

MATRIX = [
    {
        "id": "M0_both_off",
        "label": "Both Off (shipped default)",
        "throttleFullTargetContainer": -1,
        "idleBackoffEnabled": False,
        "idleBackoffMaxTicks": 8,
    },
    {
        "id": "M1_throttle_only",
        "label": "throttleFullTargetContainer=8 only",
        "throttleFullTargetContainer": 8,
        "idleBackoffEnabled": False,
        "idleBackoffMaxTicks": 8,
    },
    {
        "id": "M2_idle_backoff_only",
        "label": "idle-backoff (max-ticks=8) only",
        "throttleFullTargetContainer": -1,
        "idleBackoffEnabled": True,
        "idleBackoffMaxTicks": 8,
    },
    {
        "id": "M3_both_on",
        "label": "Both On (throttle=8 + idle-backoff=8)",
        "throttleFullTargetContainer": 8,
        "idleBackoffEnabled": True,
        "idleBackoffMaxTicks": 8,
    },
]


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as fh:
        for chunk in iter(lambda: fh.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def git_info() -> dict[str, str]:
    def out(*args: str) -> str:
        return subprocess.check_output(["git", *args], cwd=ROOT, text=True).strip()

    return {
        "commit": out("rev-parse", "HEAD"),
        "short_commit": out("rev-parse", "--short=12", "HEAD"),
        "branch": out("rev-parse", "--abbrev-ref", "HEAD"),
    }


def validate_inputs(eula: Path) -> Path:
    eula_resolved = eula.resolve()
    if not eula_resolved.is_file():
        raise SystemExit(f"Missing EULA file: {eula_resolved}")
    if eula_resolved.is_relative_to(ROOT):
        raise SystemExit(f"Refusing EULA inside repository tree: {eula_resolved} (must be in /tmp)")
    if "eula=true" not in eula_resolved.read_text(encoding="utf-8").splitlines():
        raise SystemExit("Provide a temporary accepted eula.txt containing eula=true")
    for required in (SERVER_JAR, ROOT / "work/1.21.11/source.jar", ROOT / "work/1.21.11/new-api.jar", ROOT / "smoke/1.21.11/libraries", ROOT / "smoke/1.21.11/cache"):
        if not required.exists():
            raise SystemExit(f"Missing build output {required}; run `python3 build.py` first")
    return eula_resolved


def compile_probe_plugin(work_dir: Path) -> Path:
    classes_dir = work_dir / "classes"
    classes_dir.mkdir(parents=True, exist_ok=True)
    libs = [
        ROOT / "work/1.21.11/new-api.jar",
        ROOT / "work/1.21.11/source.jar",
        ROOT / "tools-sv/annotations.jar",
        ROOT / "tools-sv/checker.jar",
        *sorted(
            p
            for p in (ROOT / "smoke/1.21.11/libraries").rglob("*.jar")
            if "paper-api-" not in p.name and "purpur-api-" not in p.name
        ),
    ]
    cp = os.pathsep.join(str(p) for p in libs if p.exists())
    subprocess.run(
        [
            "javac",
            "-proc:none",
            "-nowarn",
            "-cp",
            cp,
            "-d",
            str(classes_dir),
            str(BENCH_DIR / "HopperMatrixPlugin.java"),
        ],
        check=True,
    )
    plugin_jar = work_dir / "hopper-matrix-probe.jar"
    with zipfile.ZipFile(plugin_jar, "w", zipfile.ZIP_DEFLATED) as jar:
        for cls in sorted(classes_dir.rglob("*.class")):
            jar.write(cls, cls.relative_to(classes_dir).as_posix())
        jar.writestr(
            "plugin.yml",
            "name: HopperMatrixProbe\n"
            "main: org.ulyxspigot.bench.hopper.HopperMatrixPlugin\n"
            "version: '1.0'\n"
            "api-version: '1.21'\n",
        )
        jar.writestr(
            "META-INF/MANIFEST.MF",
            "Manifest-Version: 1.0\npaperweight-mappings-namespace: mojang\n\n",
        )
    return plugin_jar


def prepare_server_folder(folder: Path, plugin_jar: Path, eula: Path, spec: dict) -> None:
    (folder / "plugins").mkdir(parents=True, exist_ok=True)
    shutil.copyfile(plugin_jar, folder / "plugins/hopper-matrix-probe.jar")
    shutil.copyfile(eula, folder / "eula.txt")
    shutil.copyfile(SERVER_JAR, folder / "server.jar")
    shutil.copytree(ROOT / "smoke/cache", folder / "cache")
    (folder / "server.properties").write_text(
        "server-ip=127.0.0.1\n"
        "server-port=0\n"
        "level-seed=20261226\n"
        "level-type=minecraft:flat\n"
        'generator-settings={"layers":[{"block":"minecraft:bedrock","height":1}],"biome":"minecraft:plains"}\n'
        "view-distance=3\n"
        "simulation-distance=3\n"
        "spawn-protection=0\n"
        "pause-when-empty-seconds=-1\n"
        "generate-structures=false\n"
        "white-list=true\n"
        "online-mode=true\n",
        encoding="utf-8",
    )
    cfg = yaml.safe_load(TEMPLATE_YML.read_text(encoding="utf-8"))
    hoppers = cfg["performance"]["hoppers"]
    hoppers["enabled"] = True
    hoppers["throttleFullTargetContainer"] = int(spec["throttleFullTargetContainer"])
    hoppers["idle-backoff"]["enabled"] = bool(spec["idleBackoffEnabled"])
    hoppers["idle-backoff"]["max-ticks"] = int(spec["idleBackoffMaxTicks"])
    (folder / "ulyxspigot").mkdir(exist_ok=True)
    (folder / "ulyxspigot/ulyxspigot.yml").write_text(
        yaml.safe_dump(cfg, sort_keys=False), encoding="utf-8"
    )


def run_server(
    folder: Path,
    mode: str,
    config_id: str,
    result_json: Path,
    log_file: Path,
    heap_args: list[str],
    timeout_sec: int,
) -> dict:
    cmd = [
        "java",
        *heap_args,
        "-XX:ActiveProcessorCount=2",
        "-Dulyx.disposableProbe=true",
        "-Dulyxspigot.metrics.test=true",
        f"-Dulyx.hopperMode={mode}",
        f"-Dulyx.hopperConfigId={config_id}",
        f"-Dulyx.hopperResultFile={result_json}",
        "-jar",
        "server.jar",
        "--nogui",
    ]
    if hasattr(os, "geteuid") and os.geteuid() == 0:
        user = os.environ.get("PROBE_USER")
        if not user:
            raise SystemExit("Running as root requires PROBE_USER")
        for f in [folder, *folder.rglob("*")]:
            shutil.chown(f, user=user)
        cmd = ["runuser", "-u", user, "--", shutil.which("java"), *cmd[1:]]

    t0 = time.monotonic()
    proc = subprocess.run(
        cmd,
        cwd=folder,
        text=True,
        stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT,
        timeout=timeout_sec,
    )
    elapsed = round(time.monotonic() - t0, 3)
    log_file.parent.mkdir(parents=True, exist_ok=True)
    log_file.write_text(proc.stdout, encoding="utf-8")

    lines = proc.stdout.splitlines()
    if proc.returncode != 0 or "FAIL " in proc.stdout or " ERROR]" in proc.stdout or not result_json.is_file():
        print("\n".join(lines[-100:]), flush=True)
        raise RuntimeError(f"Hopper run failed ({mode}/{config_id}, rc={proc.returncode})")

    brand = f"UlyxSpigot {VERSION}"
    paper_hits = [ln for ln in lines if "Paper" in ln or "papermc.io/downloads" in ln]
    if (
        f"Loading {brand} for Minecraft" not in proc.stdout
        or f"This server is running UlyxSpigot version {VERSION}" not in proc.stdout
        or paper_hits
    ):
        print("\n".join(paper_hits or lines[-60:]), flush=True)
        raise RuntimeError(f"Branding verification failed in {mode}/{config_id}")

    payload = json.loads(result_json.read_text(encoding="utf-8"))
    payload["wall_time_sec"] = elapsed
    payload["branding_evidence"] = [
        ln
        for ln in lines
        if "Loading UlyxSpigot " in ln
        or "This server is running UlyxSpigot version" in ln
        or "PASS " in ln
    ]
    print(f"[{mode}:{config_id}] PASS in {elapsed:.2f}s", flush=True)
    return payload


def run_integration_test_transfers(eula: Path, log_path: Path) -> dict:
    print("=== Running tools-sv/integration/test_transfers.py ===", flush=True)
    t0 = time.monotonic()
    proc = subprocess.run(
        [sys.executable, str(INTEGRATION_SCRIPT), str(eula)],
        cwd=ROOT,
        text=True,
        stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT,
        timeout=420,
    )
    elapsed = round(time.monotonic() - t0, 3)
    log_path.parent.mkdir(parents=True, exist_ok=True)
    log_path.write_text(proc.stdout, encoding="utf-8")
    print(proc.stdout, end="" if proc.stdout.endswith("\n") else "\n", flush=True)
    if proc.returncode != 0:
        raise RuntimeError(f"test_transfers.py failed with exit code {proc.returncode}")

    lines = [ln.strip() for ln in proc.stdout.splitlines() if ln.strip()]
    for required_prefix in ("baseline ", "enabled "):
        matching = [ln for ln in lines if ln.startswith(required_prefix)]
        if len(matching) < 2:
            raise RuntimeError(f"Expected live + restart PASS lines for {required_prefix.strip()}, got: {lines}")
        if not any("PASS restart conservation" in ln for ln in matching):
            raise RuntimeError(f"Missing PASS restart conservation for {required_prefix.strip()}")
    return {
        "script": "tools-sv/integration/test_transfers.py",
        "status": "PASS",
        "wall_time_sec": elapsed,
        "output_lines": lines,
    }


def render_markdown_summary(data: dict) -> str:
    md: list[str] = []
    meta = data["metadata"]
    md.append(f"# S18 Hopper Matrix & Conservation Check (`{meta['git']['short_commit']}`)")
    md.append("")
    md.append(f"- **Server JAR**: `{meta['server_jar']}` (`sha256:{meta['server_jar_sha256']}`)")
    md.append(f"- **Java / OS**: `{meta['java_version']}` on `{meta['platform']}`")
    md.append(f"- **`tools-sv/integration/test_transfers.py`**: **{data['integration_test_transfers']['status']}** (`{data['integration_test_transfers']['wall_time_sec']}s`)")
    md.append("")

    md.append("## 1. 4-Combination Correctness, Cooldown (8-tick), Events & Restart Conservation")
    md.append("")
    md.append("| Matrix ID | `throttleFullTargetContainer` | `idle-backoff.enabled` | Wake Latency | 8-Tick Intervals (Mid-Drop) | Input Pull Latency (Full Target) | Unblock 1st Push | Move/Pickup Events | Pre-Restart / Post-Restart / Post-Drain Items |")
    md.append("|---|---:|---|---:|---|---:|---:|---|---|")
    for cell in data["matrix_verification"]:
        live = cell["live"]
        rst = cell["restart"]
        r1 = live["rig1_cooldown_8tick"]
        r2 = live["rig2_full_target_and_input_polling"]
        r3 = live["rig3_events"]
        pre = live["pre_restart_item_totals"]["TOTAL"]
        imm = rst["immediate_post_restart_totals"]["TOTAL"]
        fin = rst["final_post_drain_totals"]["TOTAL"]
        intervals_ok = "9x `8` ticks (`PASS`)" if r1["all_intervals_exact_8"] else str(r1["transfer_intervals_ticks"])
        ev_str = f"move:{r3['cancelled_move_events']}c/{r3['accepted_lapis_move_events']}ok, pickup:{r3['cancelled_pickup_events']}c/{r3['accepted_gold_pickup_events']}ok"
        md.append(
            f"| `{cell['id']}` | `{cell['throttleFullTargetContainer']}` | `{str(cell['idleBackoffEnabled']).lower()}` "
            f"| `{r1['wake_pickup_latency_ticks']}t` | {intervals_ok} | `{r2['input_pull_latency_while_target_full_ticks']}t` "
            f"| `{r2['unblock_first_push_latency_ticks']}t` | {ev_str} | `{pre} -> {imm} -> {fin}` (**100%**) |"
        )
    md.append("")

    bench = data["benchmark"]
    md.append("## 2. Isolated `HopperBlockEntity.pushItemsTick` Probe Cost (ABCD-DCBA Interleaved)")
    md.append("")
    md.append("| Hopper Bank | `M0_both_off` (us/tick) | `M1_throttle_only` (us/tick) | `M2_idle_backoff_only` (us/tick) | `M3_both_on` (us/tick) | `M3` Reduction vs `M0` |")
    md.append("|---|---:|---:|---:|---:|---:|")
    for bank_key, cells in bench["isolated_probe_cost"].items():
        m0 = cells["M0_both_off"]
        m1 = cells["M1_throttle_only"]
        m2 = cells["M2_idle_backoff_only"]
        m3 = cells["M3_both_on"]
        md.append(
            f"| `{bank_key}` ({m0['hopper_count']}) | {m0['mean_us_per_tick']:.2f} ({m0['mean_ns_per_hopper']:.1f} ns/h) "
            f"| {m1['mean_us_per_tick']:.2f} ({m1['reduction_vs_M0_pct']:+.1f}%) "
            f"| {m2['mean_us_per_tick']:.2f} ({m2['reduction_vs_M0_pct']:+.1f}%) "
            f"| {m3['mean_us_per_tick']:.2f} ({m3['mean_ns_per_hopper']:.1f} ns/h) "
            f"| **{m3['reduction_vs_M0_pct']:+.2f}%** |"
        )
    md.append("")

    md.append("## 3. Full-Server World Tick MSPT (ABCD-DCBA Interleaved, Empty Baseline = "
              f"{bench['baseline_empty_world_mspt']['mean_ms']:.3f} ms)")
    md.append("")
    md.append("| Workload | `M0_both_off` mean / p95 (ms) | `M1_throttle_only` mean / p95 (ms) | `M2_idle_backoff_only` mean / p95 (ms) | `M3_both_on` mean / p95 (ms) | `M3` Delta vs `M0` |")
    md.append("|---|---:|---:|---:|---:|---:|")
    for wl_key, cells in bench["live_world_mspt"].items():
        m0 = cells["M0_both_off"]
        m1 = cells["M1_throttle_only"]
        m2 = cells["M2_idle_backoff_only"]
        m3 = cells["M3_both_on"]
        md.append(
            f"| `{wl_key}` | {m0['mean_ms']:.3f} / {m0['p95_ms']:.3f} "
            f"| {m1['mean_ms']:.3f} / {m1['p95_ms']:.3f} "
            f"| {m2['mean_ms']:.3f} / {m2['p95_ms']:.3f} "
            f"| {m3['mean_ms']:.3f} / {m3['p95_ms']:.3f} "
            f"| **{m3['delta_vs_M0_pct']:+.2f}%** |"
        )
    md.append("")
    return "\n".join(md) + "\n"


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--eula", required=True, type=Path, help="Path to temporary accepted eula.txt in /tmp")
    parser.add_argument("--output-dir", required=True, type=Path, help="Directory to write S18.json, summary.md, and logs")
    args = parser.parse_args()

    eula = validate_inputs(args.eula)
    out_dir = args.output_dir.resolve()
    out_dir.mkdir(parents=True, exist_ok=True)
    logs_dir = out_dir / "logs"
    logs_dir.mkdir(parents=True, exist_ok=True)

    java_ver = subprocess.check_output(["java", "-version"], stderr=subprocess.STDOUT, text=True).splitlines()[0].strip()

    integration_result = run_integration_test_transfers(eula, logs_dir / "test_transfers.log")

    with tempfile.TemporaryDirectory(prefix="ulyx-hopper-matrix-") as tmp:
        base = Path(tmp)
        base.chmod(0o711)
        plugin_jar = compile_probe_plugin(base)

        matrix_verification = []
        for spec in MATRIX:
            cid = spec["id"]
            print(f"=== Running Cold-Boot & Restart Conservation Check: {cid} ===", flush=True)
            folder = base / f"verify-{cid}"
            prepare_server_folder(folder, plugin_jar, eula, spec)
            live_json = base / f"live-{cid}.json"
            rst_json = base / f"restart-{cid}.json"

            live_res = run_server(
                folder=folder,
                mode="verifyLive",
                config_id=cid,
                result_json=live_json,
                log_file=logs_dir / f"verify_live_{cid}.log",
                heap_args=["-Xms192m", "-Xmx768m", "-XX:+UseSerialGC"],
                timeout_sec=240,
            )
            restart_res = run_server(
                folder=folder,
                mode="verifyRestart",
                config_id=cid,
                result_json=rst_json,
                log_file=logs_dir / f"verify_restart_{cid}.log",
                heap_args=["-Xms192m", "-Xmx768m", "-XX:+UseSerialGC"],
                timeout_sec=240,
            )
            if live_res["pre_restart_item_totals"] != restart_res["immediate_post_restart_totals"]:
                raise RuntimeError(f"Restart conservation mismatch for {cid}")
            if live_res["pre_restart_item_totals"] != restart_res["final_post_drain_totals"]:
                raise RuntimeError(f"Post-drain conservation mismatch for {cid}")

            shutil.rmtree(folder)
            matrix_verification.append(
                {
                    **spec,
                    "live": live_res,
                    "restart": restart_res,
                }
            )

        print("=== Running Warmed ABCD-DCBA Hopper Matrix Benchmark & Exact Probe Audit ===", flush=True)
        bench_folder = base / "benchmark"
        prepare_server_folder(bench_folder, plugin_jar, eula, MATRIX[0])
        bench_json = base / "benchmark.json"
        bench_res = run_server(
            folder=bench_folder,
            mode="benchmark",
            config_id="ABCD_DCBA",
            result_json=bench_json,
            log_file=logs_dir / "benchmark_abcd_dcba.log",
            heap_args=["-Xms512m", "-Xmx1024m", "-XX:+AlwaysPreTouch", "-XX:+UseG1GC"],
            timeout_sec=540,
        )
        shutil.rmtree(bench_folder)

    final_data = {
        "role": "S18",
        "task": "Hopper Full/Idle Matrix Benchmark, Cooldown/Events Verification & Restart Item Conservation",
        "generated_utc": dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "metadata": {
            "version": VERSION,
            "server_jar": SERVER_JAR.name,
            "server_jar_sha256": sha256_file(SERVER_JAR),
            "git": git_info(),
            "java_version": java_ver,
            "python_version": platform.python_version(),
            "platform": platform.platform(),
            "cpu_count": os.cpu_count(),
        },
        "integration_test_transfers": integration_result,
        "matrix_verification": matrix_verification,
        "benchmark": bench_res,
    }

    s18_json = out_dir / "S18.json"
    s18_json.write_text(json.dumps(final_data, indent=2) + "\n", encoding="utf-8")
    summary_md = out_dir / "summary.md"
    summary_md.write_text(render_markdown_summary(final_data), encoding="utf-8")
    print(f"=== All S18 Hopper Matrix Checks PASSED! Wrote {s18_json} ===", flush=True)


if __name__ == "__main__":
    main()
