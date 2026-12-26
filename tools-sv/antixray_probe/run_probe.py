#!/usr/bin/env python3
"""Disposable localhost runtime probe for UlyxSpigot Anti-Xray (S21..S25).

Starts a real UlyxSpigot server in an isolated temporary directory (with
eula=true and config/paper-world-defaults.yml anti-xray.enabled=true written
ONLY inside that temporary directory), connects LocalBotClient over TCP
127.0.0.1, verifies real wire-level chunk obfuscation and instant ore reveal on
adjacent block break / left-click, then shuts down and deletes the temporary
directory.
"""
from pathlib import Path
import argparse
import json
import os
import re
import shutil
import socket
import subprocess
import sys
import tempfile
import threading
import time
import zipfile

ROOT = Path(__file__).resolve().parents[2]
MODULE = Path(__file__).resolve().parent
VERSION = (ROOT / "VERSION").read_text().strip()
SERVER_JAR = ROOT / f"UlyxSpigot-{VERSION}.jar"

PORT_RE = re.compile(r"ANTI_XRAY_PROBE_READY port=(\d+)")


def pick_free_port() -> int:
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
        sock.bind(("127.0.0.1", 0))
        return int(sock.getsockname()[1])


def build_probe_artifacts(target: Path, mc: str) -> Path:
    plugin_classes = target / "plugin_classes"
    bot_classes = target / "bot_classes"
    plugin_classes.mkdir(parents=True, exist_ok=True)
    bot_classes.mkdir(parents=True, exist_ok=True)

    lib_jars = sorted((ROOT / "smoke" / mc / "libraries").rglob("*.jar"))
    api_cp = os.pathsep.join(map(str, [ROOT / "work" / mc / "new-api.jar", *lib_jars]))
    server_cp = os.pathsep.join(map(str, [ROOT / "work" / mc / "source.jar", ROOT / "work" / mc / "new-api.jar", *lib_jars]))

    plugin_sources = sorted(
        p for p in MODULE.glob("*.java")
        if p.name not in ("LocalBotClient.java", "ClientScenarioVerifier.java")
    )
    extra_scenario_dir = MODULE / "scenarios"
    if extra_scenario_dir.is_dir():
        plugin_sources.extend(sorted(extra_scenario_dir.glob("*.java")))

    subprocess.run(
        ["javac", "-proc:none", "-nowarn", "-cp", api_cp, "-d", str(plugin_classes), *map(str, plugin_sources)],
        check=True,
    )

    plugin_jar = target / "antixray-probe.jar"
    plugin_yml = (
        "name: AntiXrayProbe\n"
        "main: org.ulyxspigot.antixrayprobe.AntiXrayProbePlugin\n"
        "version: '1.0'\n"
        "api-version: '1.21'\n"
        "commands:\n"
        "  axprobe:\n"
        "    description: Disposable Anti-Xray probe signal trigger\n"
    )
    with zipfile.ZipFile(plugin_jar, "w", zipfile.ZIP_DEFLATED) as jar:
        for cls in plugin_classes.rglob("*.class"):
            jar.write(cls, cls.relative_to(plugin_classes))
        jar.writestr("plugin.yml", plugin_yml)
        jar.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\npaperweight-mappings-namespace: mojang\n\n")

    bot_sources = [
        MODULE / "CaveRevealScenario.java",
        MODULE / "ProbeScenario.java",
        MODULE / "ClientScenarioVerifier.java",
        MODULE / "LocalBotClient.java",
    ]
    subprocess.run(
        ["javac", "-proc:none", "-nowarn", "--add-modules", "jdk.incubator.vector",
         "-cp", server_cp, "-d", str(bot_classes), *map(str, bot_sources)],
        check=True,
    )
    return bot_classes


def run_disposable_probe(report_path: Path | None, log_path: Path | None, engine_mode: int = 1, mc: str = "1.21.11") -> None:
    server_jar = ROOT / f"UlyxSpigot-{mc}-{VERSION}.jar"
    if not server_jar.is_file():
        raise FileNotFoundError(f"Built server JAR not found: {server_jar} (run build.py --mc {mc} first)")

    with tempfile.TemporaryDirectory(prefix=f"ulyx-antixray-probe-{mc}-") as tmp:
        base = Path(tmp)
        bot_classes = build_probe_artifacts(base, mc)

        server_dir = base / "server"
        (server_dir / "plugins").mkdir(parents=True)
        (server_dir / "config").mkdir(parents=True)
        shutil.copyfile(base / "antixray-probe.jar", server_dir / "plugins/antixray-probe.jar")
        shutil.copyfile(server_jar, server_dir / "server.jar")
        shutil.copytree(ROOT / "smoke" / mc / "cache", server_dir / "cache")

        # Accepted EULA and Paper world config exist strictly inside this disposable temp folder
        (server_dir / "eula.txt").write_text("eula=true\n", encoding="utf-8")
        (server_dir / "config/paper-world-defaults.yml").write_text(
            "_version: 31\n"
            "anticheat:\n"
            "  anti-xray:\n"
            "    enabled: true\n"
            f"    engine-mode: {engine_mode}\n"
            "    max-block-height: 64\n"
            "    update-radius: 2\n"
            "    lava-obscures: false\n"
            "    use-permission: false\n",
            encoding="utf-8",
        )
        chosen_port = pick_free_port()
        (server_dir / "server.properties").write_text(
            "server-ip=127.0.0.1\n"
            f"server-port={chosen_port}\n"
            "online-mode=false\n"
            "enforce-secure-profile=false\n"
            "network-compression-threshold=-1\n"
            "spawn-protection=0\n"
            "level-type=minecraft\\:flat\n"
            'generator-settings={"layers":[{"block":"minecraft:bedrock","height":1},'
            '{"block":"minecraft:deepslate","height":63},'
            '{"block":"minecraft:stone","height":48}],"biome":"minecraft:plains"}\n'
            "view-distance=4\n"
            "simulation-distance=4\n"
            "pause-when-empty-seconds=-1\n"
            "generate-structures=false\n",
            encoding="utf-8",
        )

        server_cmd = [
            "java",
            "-Xms256m",
            "-Xmx1024m",
            "-XX:+UseSerialGC",
            "--add-modules", "jdk.incubator.vector",
            "-Dulyxspigot.metrics.test=true",
            "-Dulyx.antixrayProbe=true",
            "-jar", "server.jar",
            "--nogui",
        ]

        server_lines: list[str] = []
        bound_port: list[int] = []
        ready_event = threading.Event()
        done_event = threading.Event()

        proc = subprocess.Popen(
            server_cmd,
            cwd=server_dir,
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            text=True,
            bufsize=1,
        )

        def reader() -> None:
            assert proc.stdout is not None
            for raw in proc.stdout:
                line = raw.rstrip("\r\n")
                server_lines.append(line)
                m = PORT_RE.search(line)
                if m and int(m.group(1)) > 0:
                    bound_port.append(int(m.group(1)))
                if "ANTI_XRAY_PROBE_READY" in line:
                    if not bound_port:
                        bound_port.append(chosen_port)
                    ready_event.set()
                if "Done (" in line:
                    done_event.set()

        reader_thread = threading.Thread(target=reader, daemon=True)
        reader_thread.start()

        try:
            deadline = time.monotonic() + 150.0
            while time.monotonic() < deadline:
                if proc.poll() is not None:
                    raise RuntimeError("Server exited before probe became ready:\n" + "\n".join(server_lines[-60:]))
                if ready_event.is_set() and done_event.is_set() and bound_port:
                    break
                time.sleep(0.2)
            else:
                raise TimeoutError("Timed out waiting for disposable server startup:\n" + "\n".join(server_lines[-60:]))

            port = bound_port[-1]
            print(f"Disposable UlyxSpigot server ready on 127.0.0.1:{port} (anti-xray.enabled=true, engine-mode={engine_mode})", flush=True)

            lib_jars = sorted((ROOT / "smoke" / mc / "libraries").rglob("*.jar"))
            bot_cp = os.pathsep.join(map(str, [bot_classes, ROOT / "work" / mc / "source.jar", ROOT / "work" / mc / "new-api.jar", *lib_jars]))
            bot_report = base / "bot-report.json"
            bot_cmd = [
                "java",
                "-Xmx384m",
                "-XX:+UseSerialGC",
                "--add-modules", "jdk.incubator.vector",
                "-cp", bot_cp,
                "org.ulyxspigot.antixrayprobe.LocalBotClient",
                "--host", "127.0.0.1",
                "--port", str(port),
                "--report", str(bot_report),
            ]
            bot_res = subprocess.run(bot_cmd, cwd=base, text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=90)
            print(bot_res.stdout.rstrip(), flush=True)
            if bot_res.returncode != 0:
                raise RuntimeError(f"LocalBotClient failed (exit {bot_res.returncode}):\n{bot_res.stdout}")

            proc.wait(timeout=60)
            reader_thread.join(timeout=5)
        finally:
            if proc.poll() is None:
                proc.kill()
                proc.wait(timeout=15)

        combined_log = "\n".join(server_lines)
        if log_path is not None:
            log_path.parent.mkdir(parents=True, exist_ok=True)
            log_path.write_text(combined_log + "\n=== BOT STDOUT ===\n" + bot_res.stdout, encoding="utf-8")

        if proc.returncode != 0 or "FAIL " in combined_log or " ERROR]" in combined_log:
            raise RuntimeError("Disposable server reported error or non-zero exit:\n" + "\n".join(server_lines[-80:]))
        if "PASS server-side scenario=cave_reveal completed" not in combined_log:
            raise RuntimeError("Missing server-side completion marker:\n" + "\n".join(server_lines[-60:]))

        if report_path is not None and bot_report.is_file():
            report_path.parent.mkdir(parents=True, exist_ok=True)
            payload = json.loads(bot_report.read_text(encoding="utf-8"))
            payload["engine_mode"] = engine_mode
            payload["server_port"] = bound_port[-1]
            payload["server_exit_code"] = proc.returncode
            report_path.write_text(json.dumps(payload, indent=2) + "\n", encoding="utf-8")

        print("PASS: Disposable Anti-Xray runtime server + TCP wire probe verified cleanly", flush=True)


def main() -> int:
    parser = argparse.ArgumentParser(description="Run disposable Anti-Xray runtime TCP wire probe")
    parser.add_argument("--report", type=Path, help="Optional JSON report output path")
    parser.add_argument("--log", type=Path, help="Optional combined server + bot log output path")
    parser.add_argument("--engine-mode", type=int, default=1, choices=[1, 2, 3])
    parser.add_argument("--mc", default="1.21.11", help="Minecraft version folder (default: 1.21.11)")
    args = parser.parse_args()
    run_disposable_probe(args.report, args.log, args.engine_mode, args.mc)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
