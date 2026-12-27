"""Run a real hopper probe on disposable localhost worlds after build.py.

Requires PyYAML, a JDK matching the MC version, and a caller-provided accepted Minecraft EULA file.
The plugin is installed only in the fresh temporary test directory.
"""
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
    jars = [work_dir / "new-api.jar", *sorted((smoke_dir / "libraries").rglob("*.jar"))]
    env = os.environ.copy()
    env["CLASSPATH"] = os.pathsep.join(map(str, jars))
    subprocess.run([str(javac_bin), "-proc:none", "-d", str(classes), str(MODULE / "TransferProbe.java")], env=env, check=True)
    with zipfile.ZipFile(target / "probe.jar", "w") as jar:
        for source in classes.rglob("*.class"):
            jar.write(source, source.relative_to(classes))
        api_ver = "26.2" if mc.startswith("26.") else "1.21"
        jar.writestr("plugin.yml", f"name: TransferProbe\nmain: TransferProbe\nversion: 1.0\napi-version: '{api_ver}'\n")
        jar.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\npaperweight-mappings-namespace: mojang\n\n")


def run_probe(folder: Path, restart: bool, java_bin: Path) -> None:
    cmd = [
        str(java_bin),
        "-Xms128m",
        "-Xmx768m",
        "-XX:+UseSerialGC",
        "-XX:ActiveProcessorCount=2",
        "-Dulyx.disposableProbe=true",
        "-Dulyx.verifyRestart=" + str(restart).lower(),
        "-jar",
        "server.jar",
        "--nogui",
    ]
    if os.name != "nt" and os.geteuid() == 0:
        user = os.environ["PROBE_USER"]
        if not restart:
            for file in [folder, *folder.rglob("*")]:
                shutil.chown(file, user=user)
        cmd = ["runuser", "-u", user, "--", str(java_bin), *cmd[1:]]
    result = subprocess.run(cmd, cwd=folder, text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=240)
    lines = result.stdout.splitlines()
    brand = f"UlyxSpigot {VERSION}"
    if (
        f"Loading {brand} for Minecraft" not in result.stdout
        or f"This server is running UlyxSpigot version {VERSION}" not in result.stdout
        or any("Paper" in line or "papermc.io/downloads" in line for line in lines)
    ):
        print("\n".join(line for line in lines if "paper" in line.lower() or "UlyxSpigot" in line))
        raise RuntimeError("Unexpected bootstrap or runtime branding")
    expected = (
        ("PASS restart conservation",)
        if restart
        else ("PASS cancellation, full destination", "PASS item pickup cancellation, hopper chain")
    )
    if (
        result.returncode
        or not all(marker in result.stdout for marker in expected)
        or "FAIL " in result.stdout
        or " ERROR]" in result.stdout
    ):
        print("\n".join(lines[-90:]))
        raise RuntimeError("Transfer probe failed")
    print(
        folder.name,
        *[
            line
            for line in lines
            if "PASS " in line
            or "Loading UlyxSpigot " in line
            or "running UlyxSpigot version" in line
            or "UlyxSpigot updates:" in line
        ],
        flush=True,
    )


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Run hopper transfer conservation probe.")
    parser.add_argument("eula", type=Path, help="Path to accepted Minecraft eula.txt")
    parser.add_argument("--mc", default="1.21.11", help="Minecraft version folder (default: 1.21.11)")
    args = parser.parse_args(argv)

    if "eula=true" not in args.eula.read_text(encoding="utf-8").splitlines():
        raise SystemExit("Provide a Minecraft eula.txt you have already accepted")
    if os.name != "nt" and os.geteuid() == 0 and not os.environ.get("PROBE_USER"):
        raise SystemExit("Set PROBE_USER to an unprivileged user")

    mc = args.mc
    meta_path = ROOT / "version.json"
    if not meta_path.is_file():
        meta_path = ROOT / mc / "version.json"
    meta = json.loads(meta_path.read_text(encoding="utf-8"))
    _, java_bin, javac_bin, _ = resolve_jdk(int(meta["java_version"]))
    server_jar = ROOT / f"UlyxSpigot-{mc}-{VERSION}.jar"
    if not server_jar.is_file():
        raise FileNotFoundError(f"Missing server JAR: {server_jar}")

    with tempfile.TemporaryDirectory(prefix=f"ulyx-probe-{mc}-") as tmp:
        base = Path(tmp)
        if os.name != "nt":
            base.chmod(0o711)
        build_plugin(base, mc, javac_bin)
        for enabled in (False, True):
            folder = base / ("enabled" if enabled else "baseline")
            (folder / "plugins").mkdir(parents=True)
            shutil.copyfile(base / "probe.jar", folder / "plugins/probe.jar")
            shutil.copyfile(args.eula, folder / "eula.txt")
            shutil.copyfile(server_jar, folder / "server.jar")
            shutil.copytree(ROOT / "smoke" / mc / "cache", folder / "cache")
            (folder / "server.properties").write_text(
                "server-ip=127.0.0.1\nserver-port=0\nlevel-type=minecraft:flat\n"
                'generator-settings={"layers":[{"block":"minecraft:bedrock","height":1}],"biome":"minecraft:plains"}\n'
                "view-distance=3\nsimulation-distance=3\npause-when-empty-seconds=-1\n"
                "generate-structures=false\nwhite-list=true\nonline-mode=true\n",
                encoding="utf-8",
            )
            template = ROOT / "src/main/resources/configurations/ulyxspigot.yml"
            if not template.is_file():
                template = ROOT / mc / "src/main/resources/configurations/ulyxspigot.yml"
            config = yaml.safe_load(template.read_text(encoding="utf-8"))
            perf = config["performance"]
            config["asynchronous"]["mob-spawning"]["enabled"] = enabled
            config["asynchronous"]["tracker"]["enabled"] = enabled
            config["asynchronous"]["chunks-sending"]["enabled"] = enabled
            config["asynchronous"]["packet-sending"]["enabled"] = enabled
            config["experimental"]["reduceChunkMidTickTaskExecution"] = enabled
            config["experimental"]["prestartVirtualThreads"] = enabled
            for key in perf["virtual-threads"]:
                perf["virtual-threads"][key] = enabled
            perf["hoppers"]["idle-backoff"]["enabled"] = enabled
            perf["player-autosave-budget"]["enabled"] = enabled
            perf["dirty-inventory-tracking"] = enabled
            perf["adaptive-entity-tracking"] = enabled
            perf["adaptive-mob-ai"] = enabled
            perf["chunk-send-budget"]["enabled"] = enabled
            perf["redundant-metadata-suppression"] = enabled
            (folder / "ulyxspigot").mkdir()
            (folder / "ulyxspigot/ulyxspigot.yml").write_text(yaml.safe_dump(config, sort_keys=False), encoding="utf-8")
            run_probe(folder, False, java_bin)
            run_probe(folder, True, java_bin)
            shutil.rmtree(folder)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
