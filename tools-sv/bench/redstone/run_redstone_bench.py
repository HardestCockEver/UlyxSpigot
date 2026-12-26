#!/usr/bin/env python3
"""Compile and execute the UlyxSpigot Prompt 6 Redstone & Observer benchmark/verification harness.

Runs after `python3 build.py` against `work/source.jar` and `work/new-api.jar` in a clean
temporary directory so no temporary `ulyxspigot/` files ever pollute the repository root.
"""
from __future__ import annotations

import argparse
from datetime import datetime, timezone
import hashlib
import json
import os
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[3]
HARNESS_SRC = Path(__file__).resolve().with_name("RedstoneBenchHarness.java")


def sha256_of(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def build_classpath() -> str:
    entries = [
        ROOT / "work/1.21.11/source.jar",
        ROOT / "work/1.21.11/new-api.jar",
        ROOT / "tools-sv/annotations.jar",
        ROOT / "tools-sv/checker.jar",
        ROOT / "tools-sv/jsr305.jar",
        ROOT / "tools-sv/bstats-base.jar",
        *sorted((ROOT / "smoke/1.21.11/libraries").rglob("*.jar")),
    ]
    missing = [str(p) for p in entries[:2] if not p.is_file()]
    if missing:
        raise SystemExit(f"Missing build artifacts ({', '.join(missing)}). Run `python3 build.py` first.")
    return os.pathsep.join(str(p.resolve()) for p in entries if p.is_file())


def render_markdown_summary(results: dict, meta: dict) -> str:
    lines = [
        "# UlyxSpigot P6 Redstone, Observer, Piston & Hopper Benchmark Summary",
        "",
        f"- **Commit**: `{meta['git_commit']}` (`{meta['git_short_commit']}`)",
        f"- **Version**: `{meta['version']}`",
        f"- **JAR SHA-256**: `{meta['jar_sha256']}`",
        f"- **UTC Timestamp**: `{meta['ran_utc']}`",
        f"- **Java / OS**: `{results['java_version']}` on `{results['os_name']}` (`{results['os_arch']}`, `{results['available_processors']}` vCPU)",
        f"- **ABBA Protocol**: `{results['warmup_abba_pairs']}` warmup ABBA pairs + `{results['measured_abba_pairs']}` measured ABBA pairs (`{results['measured_abba_pairs'] * 2}` samples/variant)",
        f"- **Invariant Checks Passed**: `{results['checks_passed']}`",
        f"- **Source Anomalies Reproduced**: `{results['anomalies_reproduced']}`",
        "",
        "## ABBA Micro-Benchmark Table",
        "",
        "| Benchmark ID | Workload | A Median (ns/op) | A p95 (ns/op) | B Median (ns/op) | B p95 (ns/op) | B vs A Median (%) |",
        "|---|---|---:|---:|---:|---:|---:|",
    ]
    for b in results["benchmarks"]:
        lines.append(
            f"| `{b['id']}` | {b['description']} | {b['A_median_ns_per_op']:.2f} | {b['A_p95_ns_per_op']:.2f} | "
            f"{b['B_median_ns_per_op']:.2f} | {b['B_p95_ns_per_op']:.2f} | {b['B_vs_A_median_delta_pct']:+.2f}% |"
        )
    lines.extend([
        "",
        "## Reproduced Source-Level Anomalies",
        "",
        "| Code | Source Location | Empirical Proof |",
        "|---|---|---|",
    ])
    for a in results["anomalies"]:
        ev = json.dumps(a["evidence"], ensure_ascii=False)
        lines.append(f"| `{a['code']}` | `{a['source']}` | {a['finding']} (`{ev}`) |")
    lines.extend([
        "",
        "## Invariant Checks",
        "",
        "| Check ID | Status | Summary |",
        "|---|---|---|",
    ])
    for c in results["checks"]:
        lines.append(f"| `{c['id']}` | `{c['status']}` | {c['summary']} |")
    lines.append("")
    return "\n".join(lines)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output-dir", type=Path, default=ROOT / "work/redstone-bench")
    parser.add_argument("--warmup-rounds", type=int, default=3)
    parser.add_argument("--measure-rounds", type=int, default=4)
    parser.add_argument("--eula", type=Path, default=None,
                        help="Optional user-accepted eula.txt to also run tools-sv/integration/test_transfers.py")
    args = parser.parse_args()

    out_dir = args.output_dir.resolve()
    out_dir.mkdir(parents=True, exist_ok=True)
    classpath = build_classpath()

    version = (ROOT / "VERSION").read_text(encoding="utf-8").strip()
    server_jar = ROOT / f"UlyxSpigot-1.21.11-{version}.jar"
    git_commit = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
    git_short = subprocess.check_output(["git", "rev-parse", "--short=12", "HEAD"], cwd=ROOT, text=True).strip()

    with tempfile.TemporaryDirectory(prefix="ulyx-redstone-bench-") as tmp:
        tmp_path = Path(tmp)
        classes_dir = tmp_path / "classes"
        run_dir = tmp_path / "run"
        classes_dir.mkdir()
        run_dir.mkdir()

        subprocess.run(
            [
                "javac",
                "-proc:none",
                "--add-modules", "jdk.incubator.vector",
                "-nowarn",
                "-cp", classpath,
                "-d", str(classes_dir),
                str(HARNESS_SRC),
            ],
            check=True,
        )

        json_out = out_dir / "redstone-bench-results.json"
        proc = subprocess.run(
            [
                "java",
                "-Xms512m",
                "-Xmx1024m",
                "-XX:+UseG1GC",
                "-Dulyxspigot.metrics.test=true",
                "--add-modules", "jdk.incubator.vector",
                "-cp", str(classes_dir) + os.pathsep + classpath,
                "org.ulyxspigot.ulyxspigot.bench.RedstoneBenchHarness",
                "--json-out", str(json_out),
                "--warmup-rounds", str(args.warmup_rounds),
                "--measure-rounds", str(args.measure_rounds),
            ],
            cwd=run_dir,
            text=True,
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            timeout=300,
        )
        print(proc.stdout, end="", flush=True)
        (out_dir / "harness-stdout.log").write_text(proc.stdout, encoding="utf-8")
        if proc.returncode != 0:
            raise SystemExit(proc.returncode)

    if args.eula is not None:
        subprocess.run(
            ["python3", str(ROOT / "tools-sv/integration/test_transfers.py"), str(args.eula.resolve())],
            cwd=ROOT,
            check=True,
        )

    results = json.loads((out_dir / "redstone-bench-results.json").read_text(encoding="utf-8"))
    meta = {
        "project": "UlyxSpigot",
        "version": version,
        "git_commit": git_commit,
        "git_short_commit": git_short,
        "jar_sha256": sha256_of(server_jar) if server_jar.is_file() else "n/a",
        "ran_utc": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
    }
    (out_dir / "build-meta.json").write_text(json.dumps(meta, indent=2) + "\n", encoding="utf-8")
    summary_md = render_markdown_summary(results, meta)
    (out_dir / "redstone-bench-summary.md").write_text(summary_md, encoding="utf-8")


if __name__ == "__main__":
    main()
