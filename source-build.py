"""Multi-version clean source build for UlyxSpigot (reads <mc>/version.json)."""
from __future__ import annotations

import argparse
import hashlib
import io
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import zipfile

REPO_ROOT = Path(__file__).resolve().parent
sys.path.insert(0, str(REPO_ROOT / "tools-sv"))

from jdk_util import discover_versions, download_file, resolve_jdk
from materialize import prepare


def run(*args: object, env: dict[str, str] | None = None, cwd: Path | str | None = None) -> None:
    str_args = [str(a) for a in args]
    proc = subprocess.run(str_args, env=env, cwd=str(cwd) if cwd else None)
    if proc.returncode != 0:
        raise SystemExit(proc.returncode)


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as fh:
        for chunk in iter(lambda: fh.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def check_hash(path: Path, digest: str) -> None:
    actual = sha256_file(path)
    if actual != digest:
        raise ValueError(f"SHA-256 mismatch for {path}: expected {digest}, got {actual}")


def overlay(base: Path | io.BytesIO, target: Path, *roots: Path) -> None:
    files = {
        f.relative_to(root).as_posix(): f
        for root in roots
        if root.is_dir()
        for f in root.rglob("*")
        if f.is_file()
    }
    with zipfile.ZipFile(base) as src, zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED) as dst:
        for n in src.namelist():
            if n not in files:
                dst.writestr(n, src.read(n))
        for n, f in files.items():
            dst.write(f, n)


def java_env(classpath: list[Path | str] | None = None) -> dict[str, str]:
    env = os.environ.copy()
    if classpath is not None:
        env["CLASSPATH"] = os.pathsep.join(str(p) for p in classpath)
    return env


def ensure_paper_inputs(meta: dict, work_dir: Path, smoke_dir: Path, java_bin: Path, version: str) -> tuple[Path, Path]:
    work_dir.mkdir(parents=True, exist_ok=True)
    smoke_dir.mkdir(parents=True, exist_ok=True)
    clip_file = work_dir / "latest-clip.jar"
    server_file = work_dir / "latest.jar"
    ua = f"UlyxSpigot/{version} (Paper fork build)"

    if not clip_file.is_file():
        download_file(meta["clip_url"], clip_file, meta["clip_hash"], user_agent=ua)
    check_hash(clip_file, meta["clip_hash"])

    if not server_file.is_file() or not (smoke_dir / "libraries").is_dir():
        cache = smoke_dir / "cache"
        cache.mkdir(parents=True, exist_ok=True)
        with zipfile.ZipFile(clip_file) as clip:
            digest, url, name = clip.read("META-INF/download-context").decode("utf-8").strip().split("\t")
        mojang_jar = cache / name
        if not mojang_jar.is_file():
            download_file(url, mojang_jar, digest, user_agent=ua)
        check_hash(mojang_jar, digest)
        run(java_bin, "-Xmx420m", "-Dpaperclip.patchonly=true", "-jar", clip_file.resolve(), cwd=smoke_dir)
        extracted_server = smoke_dir / meta["server_jar_rel"]
        shutil.copyfile(extracted_server, server_file)
    check_hash(server_file, meta["server_hash"])
    return clip_file, server_file


def resolve_source_entry(entry: str, version_dir: Path, work_dir: Path) -> Path:
    if entry.startswith("@generated/"):
        return work_dir / "generated" / entry[len("@generated/"):]
    return version_dir / entry


def build_version(version_dir: Path, explicit_java_home: str | None = None) -> Path:
    os.chdir(REPO_ROOT)
    version = (REPO_ROOT / "VERSION").read_text(encoding="utf-8").strip()
    meta = json.loads((version_dir / "version.json").read_text(encoding="utf-8"))
    mc_ver = meta["mc_version"]
    required_java = int(meta["java_version"])

    java_home, java_bin, javac_bin, detected_major = resolve_jdk(required_java, explicit_java_home)
    upstream_label = f"Purpur #{meta['purpur_build']}" if meta.get("upstream") == "purpur" and "purpur_build" in meta else f"Paper #{meta['paper_build']}"
    print(f"=== Building UlyxSpigot {mc_ver} ({version}) | {upstream_label} | JDK {detected_major} ({java_home}) ===")

    work_dir = REPO_ROOT / "work" / mc_ver
    smoke_dir = REPO_ROOT / "smoke" / mc_ver
    clip_file, server_file = ensure_paper_inputs(meta, work_dir, smoke_dir, java_bin, version)

    failed_patches = prepare(version_dir, work_dir, java_bin=java_bin, repo_root=REPO_ROOT)
    if failed_patches:
        raise RuntimeError(
            f"Patch(es) failed --fuzz=0 for {mc_ver}:\n  " + "\n  ".join(failed_patches)
        )

    libs: list[Path] = [
        p.resolve()
        for p in sorted((smoke_dir / "libraries").rglob("*.jar"))
        if "paper-api-" not in p.name and "purpur-api-" not in p.name
    ]
    for dep in ("checker", "annotations", "jsr305", "bstats-base"):
        libs.append((REPO_ROOT / "tools-sv" / f"{dep}.jar").resolve())

    api_src_dir = version_dir / "api-src" / "main" / "java"
    api_sources = sorted(api_src_dir.rglob("*.java"))
    raw_sources = [
        line.strip()
        for line in (version_dir / "lists" / "sources.txt").read_text(encoding="utf-8").splitlines()
        if line.strip()
    ]
    server_sources = [resolve_source_entry(s, version_dir, work_dir).resolve() for s in raw_sources]

    new_api_jar = (work_dir / "new-api.jar").resolve()
    source_jar = (work_dir / "source.jar").resolve()
    output_jar = (REPO_ROOT / f"UlyxSpigot-{mc_ver}-{version}.jar").resolve()

    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp).resolve()
        with zipfile.ZipFile(clip_file) as clip:
            original_api = clip.read(next(n for n in clip.namelist() if ("/paper-api/" in n or "/purpur-api/" in n) and n.endswith(".jar")))
        api_jar = root / "api.jar"
        api_jar.write_bytes(original_api)

        javac_base = [
            str(javac_bin),
            "-J-Xmx560m",
            "-J-XX:+UseSerialGC",
            "-proc:none",
            "-parameters",
            "-nowarn",
            "-Xmaxerrs",
            "400",
            "--add-modules",
            "jdk.incubator.vector",
        ]

        # Compile API overrides (SIMD + MapPalette)
        api_out = root / "api"
        api_out.mkdir(parents=True, exist_ok=True)
        api_argfile = root / "api.args"
        api_argfile.write_text("\n".join(f'"{p.as_posix()}"' for p in api_sources), encoding="utf-8")
        run(
            *javac_base,
            "-d",
            api_out,
            f"@{api_argfile}",
            env=java_env([api_jar, *libs]),
        )

        # Rewrite API display literals via BrandOutput
        tool_out = root / "tools"
        tool_out.mkdir(parents=True, exist_ok=True)
        tool_cp = [api_jar, *libs]
        run(
            javac_bin,
            "-proc:none",
            "-d",
            tool_out,
            (REPO_ROOT / "tools-sv" / "BrandOutput.java").resolve(),
            env=java_env(tool_cp),
        )
        run(
            java_bin,
            "-Xmx160m",
            "BrandOutput",
            api_jar,
            api_out,
            env=java_env([tool_out, *tool_cp]),
        )
        overlay(io.BytesIO(original_api), new_api_jar, api_out)

        # Compile patched + custom server sources
        server_out = root / "server"
        server_out.mkdir(parents=True, exist_ok=True)
        srv_argfile = root / "server.args"
        srv_argfile.write_text("\n".join(f'"{p.as_posix()}"' for p in server_sources), encoding="utf-8")
        server_cp = [new_api_jar, *libs]
        run(
            *javac_base,
            "-d",
            server_out,
            f"@{srv_argfile}",
            env=java_env([server_file.resolve(), *server_cp]),
        )

        # Rewrite server display literals + inner MANIFEST.MF via BrandOutput
        run(
            java_bin,
            "-Xmx160m",
            "BrandOutput",
            server_file.resolve(),
            server_out,
            version,
            env=java_env([tool_out, *server_cp]),
        )

        # Embed bStats runtime classes + MIT license
        bstats_root = root / "bstats"
        bstats_root.mkdir(parents=True, exist_ok=True)
        with zipfile.ZipFile(REPO_ROOT / "tools-sv" / "bstats-base.jar") as bstats:
            for name in bstats.namelist():
                if not name.endswith(".class") or name.startswith("META-INF/"):
                    continue
                target = bstats_root / name
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(bstats.read(name))
        license_file = REPO_ROOT / "licenses" / "BSTATS-LICENSE.txt"
        if license_file.is_file():
            license_target = bstats_root / "META-INF" / "licenses" / "bStats-LICENSE.txt"
            license_target.parent.mkdir(parents=True, exist_ok=True)
            license_target.write_bytes(license_file.read_bytes())

        overlay(server_file, source_jar, server_out, bstats_root)
        cfg_dir = version_dir / "src" / "main" / "resources" / "configurations"
        with zipfile.ZipFile(source_jar, "a") as jar:
            for name in ("ulyxspigot", "pufferfish"):
                jar.write(cfg_dir / f"{name}.yml", f"configurations/{name}.yml")

        # Verify API symbol parity and JVM bytecode verification
        run(
            javac_bin,
            "-proc:none",
            "-d",
            tool_out,
            (REPO_ROOT / "tools-sv" / "Verify.java").resolve(),
            (REPO_ROOT / "tools-sv" / "ApiCheck.java").resolve(),
            env=java_env(server_cp),
        )
        run(java_bin, "-Xmx192m", "ApiCheck", server_file.resolve(), source_jar, env=java_env([tool_out, *server_cp]))
        run(java_bin, "-Xmx192m", "ApiCheck", api_jar, new_api_jar, env=java_env([tool_out, *server_cp]))
        run(
            java_bin,
            "-Xmx384m",
            "-Xverify:all",
            "--add-modules",
            "jdk.incubator.vector",
            "Verify",
            server_out,
            api_out,
            env=java_env([tool_out, source_jar, *server_cp]),
        )

        # Package Paperclip JAR
        run(
            sys.executable,
            REPO_ROOT / "tools-sv" / "package.py",
            clip_file.resolve(),
            source_jar,
            output_jar,
            new_api_jar,
            meta["bundle_version_entry"],
        )

    output = subprocess.check_output(
        [str(java_bin), "-Xmx384m", "-jar", str(output_jar), "--version"],
        cwd=smoke_dir,
        text=True,
    )
    print(output.strip())
    if output.strip().splitlines()[-1] != version:
        raise ValueError(f"Unexpected server version for {mc_ver}: {output.strip()!r} (expected {version!r})")
    print(f"Built {output_jar.name} ({len(server_sources)} server sources, {len(api_sources)} API overrides)")
    return output_jar


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Build UlyxSpigot for one or all Minecraft versions.")
    parser.add_argument("--mc", default="all", help="Version folder name (e.g. 1.21.11, 26.2) or 'all'")
    parser.add_argument("--java-home", default=None, help="Explicit JAVA_HOME override")
    args = parser.parse_args(argv)

    versions = discover_versions(REPO_ROOT, args.mc)
    for vdir in versions:
        build_version(vdir, explicit_java_home=args.java_home)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
