"""Multi-version regression test runner for UlyxSpigot."""
from __future__ import annotations

import argparse
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile

REPO_ROOT = Path(__file__).resolve().parent
sys.path.insert(0, str(REPO_ROOT / "tools-sv"))

from jdk_util import discover_versions, resolve_jdk

DEFAULT_TESTS = [
    "PacketRegression",
    "net.minecraft.network.protocol.game.ChunkRegression",
    "org.ulyxspigot.ulyxspigot.network.FilterRegression",
    "PerformanceConfigRegression",
    "org.ulyxspigot.ulyxspigot.AdaptiveRegression",
    "PaletteTest",
    "org.ulyxspigot.ulyxspigot.async.Regression",
    "net.minecraft.server.level.WorldTickRegression",
    "net.minecraft.world.inventory.InventoryRegression",
    "net.minecraft.world.level.block.entity.HopperRegression",
    "MetricsRegression",
    "net.minecraft.network.protocol.game.ChunkWireRegression",
    "MovementDefaultsRegression",
    "io.papermc.paper.antixray.AntiXrayEquivalenceRegression",
    "AntiXrayConfigRegression",
    "net.minecraft.network.protocol.game.BlockEntityShieldRegression",
    "org.ulyxspigot.ulyxspigot.antixray.LineOfSightHiderRegression",
    "MiningPatternRegression",
    "net.minecraft.world.level.block.entity.FurnaceRegression",
    "RuntimeBugFixesRegression",
    "ParallelWorldScratchRegression",
    "WorldOwnershipGuardRegression",
    "ConfigUsageAudit",
    "PurpurIntegrationRegression",
    "LeafNetworkWireRegression",
    "LeafJoinAndIdleRegression",
    "LeafCoreOptimizationsRegression",
]


def test_version(version_dir: Path, explicit_java_home: str | None = None, only: list[str] | None = None) -> None:
    meta = json.loads((version_dir / "version.json").read_text(encoding="utf-8"))
    mc_ver = meta["mc_version"]
    required_java = int(meta["java_version"])
    java_home, java_bin, javac_bin, detected_major = resolve_jdk(required_java, explicit_java_home)

    work_dir = (REPO_ROOT / "work" / mc_ver).resolve()
    smoke_dir = (REPO_ROOT / "smoke" / mc_ver).resolve()
    source_jar = work_dir / "source.jar"
    new_api_jar = work_dir / "new-api.jar"
    if not source_jar.is_file() or not new_api_jar.is_file():
        raise FileNotFoundError(f"Missing built jars for {mc_ver}; run `python3 build.py --mc {mc_ver}` first.")

    cp_entries: list[str] = [
        str(source_jar),
        str(new_api_jar),
        str((REPO_ROOT / "tools-sv" / "annotations.jar").resolve()),
        str((REPO_ROOT / "tools-sv" / "checker.jar").resolve()),
        str((REPO_ROOT / "tools-sv" / "bstats-base.jar").resolve()),
        *(str(p.resolve()) for p in sorted((smoke_dir / "libraries").rglob("*.jar"))),
    ]

    # Allow version-specific suite lists in version.json["tests"] if present.
    suite_names = list(meta.get("tests", DEFAULT_TESTS))
    if only:
        wanted = {t.strip() for t in only if t.strip()}
        suite_names = [t for t in suite_names if t in wanted or t.split(".")[-1] in wanted]
        if not suite_names:
            raise RuntimeError(f"No matching test suites for filter: {only}")

    print(f"=== Testing UlyxSpigot {mc_ver} ({len(suite_names)} suites) | JDK {detected_major} ({java_home}) ===")

    files: list[Path] = []
    for name in suite_names:
        simple = name.split(".")[-1]
        override = version_dir / "test-src" / f"{simple}.java"
        files.append(override.resolve() if override.is_file() else (REPO_ROOT / "tools-sv" / f"{simple}.java").resolve())

    with tempfile.TemporaryDirectory() as tmp:
        tmp_path = Path(tmp).resolve()
        argfile = tmp_path / "tests.args"
        argfile.write_text("\n".join(f'"{f.as_posix()}"' for f in files), encoding="utf-8")
        compile_env = os.environ.copy()
        compile_env["CLASSPATH"] = os.pathsep.join(cp_entries)
        subprocess.run(
            [
                str(javac_bin),
                "-proc:none",
                "--add-modules",
                "jdk.incubator.vector",
                "-nowarn",
                "-d",
                str(tmp_path),
                f"@{argfile}",
            ],
            env=compile_env,
            check=True,
        )

        run_env = os.environ.copy()
        run_env["CLASSPATH"] = os.pathsep.join([str(tmp_path), *cp_entries])
        for name in suite_names:
            subprocess.run(
                [
                    str(java_bin),
                    "-XX:+UseSerialGC",
                    "-Xmx512m",
                    "-Dulyxspigot.metrics.test=true",
                    f"-Dulyx.mcVersion={mc_ver}",
                    f"-Dulyx.workDir={work_dir}",
                    f"-Dulyx.versionDir={version_dir.resolve()}",
                    f"-Dantixray.baselineJar={work_dir / 'latest.jar'}",
                    "--add-modules",
                    "jdk.incubator.vector",
                    name,
                ],
                cwd=tmp_path,
                env=run_env,
                check=True,
                timeout=180,
            )


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Run UlyxSpigot regression suites for one or all Minecraft versions.")
    parser.add_argument("--mc", default="all", help="Version folder name (e.g. 1.21.11, 26.2) or 'all'")
    parser.add_argument("--java-home", default=None, help="Explicit JAVA_HOME override")
    parser.add_argument("--test", action="append", default=None, help="Run only named test suite(s)")
    args = parser.parse_args(argv)

    for vdir in discover_versions(REPO_ROOT, args.mc):
        test_version(vdir, explicit_java_home=args.java_home, only=args.test)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
