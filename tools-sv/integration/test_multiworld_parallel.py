"""Live 4-world integration probe for Parallel World Ticking on disposable localhost worlds."""
from __future__ import annotations

import argparse
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import zipfile
import yaml

ROOT = Path(__file__).resolve().parents[2]
MODULE = Path(__file__).resolve().parent
VERSION = (ROOT / "VERSION").read_text(encoding="utf-8").strip()
sys.path.insert(0, str(ROOT / "tools-sv"))
from jdk_util import resolve_jdk


def build_plugin(target: Path, mc: str, javac_bin: Path) -> None:
    classes = target / "classes"
    classes.mkdir(parents=True, exist_ok=True)
    work_dir = ROOT / "work" / mc
    smoke_dir = ROOT / "smoke" / mc
    jars = [
        work_dir / "source.jar",
        work_dir / "new-api.jar",
        *sorted((smoke_dir / "libraries").rglob("*.jar")),
    ]
    env = os.environ.copy()
    env["CLASSPATH"] = os.pathsep.join(map(str, jars))
    subprocess.run(
        [str(javac_bin), "-proc:none", "-d", str(classes), str(MODULE / "MultiWorldParallelProbe.java")],
        env=env,
        check=True,
    )
    with zipfile.ZipFile(target / "mw-probe.jar", "w") as jar:
        for source in classes.rglob("*.class"):
            jar.write(source, source.relative_to(classes))
        api_ver = "26.2" if mc.startswith("26.") else "1.21"
        jar.writestr(
            "plugin.yml",
            f"name: MultiWorldParallelProbe\nmain: MultiWorldParallelProbe\nversion: 1.0\napi-version: '{api_ver}'\n",
        )
        jar.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\npaperweight-mappings-namespace: mojang\n\n")


def run_server(folder: Path, expect_parallel: bool, restart: bool, java_bin: Path) -> str:
    cmd = [
        str(java_bin),
        "-Xms256m",
        "-Xmx1024m",
        "-XX:+UseSerialGC",
        "-XX:ActiveProcessorCount=4",
        "-Dulyx.disposableProbe=true",
        f"-Dulyx.expectParallel={str(expect_parallel).lower()}",
        f"-Dulyx.verifyRestart={str(restart).lower()}",
        "-jar",
        "server.jar",
        "--nogui",
    ]
    proc = subprocess.run(cmd, cwd=folder, text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=240)
    out = proc.stdout
    expected = "PASS multiworld restart conservation" if restart else f"PASS multiworld parallel probe (expectParallel={str(expect_parallel).lower()})"
    if proc.returncode != 0 or expected not in out or "FAIL " in out:
        print("\n".join(out.splitlines()[-100:]))
        raise RuntimeError(f"MultiWorldParallelProbe failed (expectParallel={expect_parallel}, restart={restart}, rc={proc.returncode})")
    for line in out.splitlines():
        if "PROBE_STATS" in line or "PASS multiworld" in line or "Parallel world ticker started" in line:
            print(f"  [{folder.name}] {line}", flush=True)
    return out


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Run 4-world Parallel World Ticking live probe.")
    parser.add_argument("eula", type=Path, help="Path to temporary accepted eula.txt")
    parser.add_argument("--mc", default="1.21.11", help="Minecraft version folder")
    args = parser.parse_args(argv)

    if "eula=true" not in args.eula.read_text(encoding="utf-8").splitlines():
        raise SystemExit("Provide a Minecraft eula.txt containing eula=true")

    mc = args.mc
    meta_path = ROOT / "version.json"
    if not meta_path.is_file():
        meta_path = ROOT / mc / "version.json"
    meta = json.loads(meta_path.read_text(encoding="utf-8"))
    _, java_bin, javac_bin, _ = resolve_jdk(int(meta["java_version"]))
    server_jar = ROOT / f"UlyxSpigot-{mc}-{VERSION}.jar"
    if not server_jar.is_file():
        raise FileNotFoundError(f"Missing server JAR: {server_jar}")

    print(f"=== MultiWorldParallelProbe ({mc}) ===", flush=True)
    with tempfile.TemporaryDirectory(prefix=f"ulyx-mw-{mc}-") as tmp:
        base = Path(tmp)
        build_plugin(base, mc, javac_bin)
        for enabled in (False, True):
            folder = base / ("parallel_on" if enabled else "parallel_off")
            (folder / "plugins").mkdir(parents=True)
            shutil.copyfile(base / "mw-probe.jar", folder / "plugins/mw-probe.jar")
            shutil.copyfile(args.eula, folder / "eula.txt")
            shutil.copyfile(server_jar, folder / "server.jar")
            shutil.copytree(ROOT / "smoke" / mc / "cache", folder / "cache")
            (folder / "server.properties").write_text(
                "server-ip=127.0.0.1\nserver-port=0\nlevel-type=minecraft:flat\n"
                'generator-settings={"layers":[{"block":"minecraft:bedrock","height":1}],"biome":"minecraft:plains"}\n'
                "view-distance=2\nsimulation-distance=2\npause-when-empty-seconds=-1\n"
                "generate-structures=false\nwhite-list=true\nonline-mode=true\nallow-nether=true\n",
                encoding="utf-8",
            )
            template = ROOT / "src/main/resources/configurations/ulyxspigot.yml"
            if not template.is_file():
                template = ROOT / mc / "src/main/resources/configurations/ulyxspigot.yml"
            config = yaml.safe_load(template.read_text(encoding="utf-8"))
            config["performance"]["collect-world-mspt"] = True
            pwt = config["experimental"]["parallel-world-ticking"]
            pwt["enabled"] = enabled
            pwt["threads"] = 2
            pwt["min-active-worlds"] = 2
            pwt["min-average-mspt"] = 0.0
            pwt["pinned-coordinator-worlds"] = []
            (folder / "ulyxspigot").mkdir()
            (folder / "ulyxspigot/ulyxspigot.yml").write_text(yaml.safe_dump(config, sort_keys=False), encoding="utf-8")
            run_server(folder, expect_parallel=enabled, restart=False, java_bin=java_bin)
            run_server(folder, expect_parallel=enabled, restart=True, java_bin=java_bin)
            shutil.rmtree(folder)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
