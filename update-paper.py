#!/usr/bin/env python3
"""Check and apply upstream Paper updates via PaperMC Fill v3 API.

If the target version.json sets "upstream": "purpur", --discover/--check/--apply
delegate cleanly to update-purpur.py (Purpur API v2). Legacy Paper Fill v3
behavior is preserved for non-Purpur version.json entries.
"""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import urllib.error
import urllib.request
import zipfile

REPO_ROOT = Path(__file__).resolve().parent
sys.path.insert(0, str(REPO_ROOT / "tools-sv"))

from jdk_util import discover_versions, download_file, resolve_jdk
from materialize import prepare

FILL_BASE = "https://fill.papermc.io/v3/projects/paper"
USER_AGENT = "UlyxSpigot/0.1.0 (https://github.com/HardestCockEver/UlyxSpigot)"
PURPUR_UPDATER = REPO_ROOT / "update-purpur.py"


def _is_purpur_upstream(version_dir: Path) -> bool:
    meta_path = version_dir / "version.json"
    if not meta_path.is_file():
        return False
    meta = json.loads(meta_path.read_text(encoding="utf-8"))
    return str(meta.get("upstream", "")).strip().lower() == "purpur"


def _delegate_purpur(
    mode_flag: str,
    mc: str | None = None,
    explicit_build: int | None = None,
    verify_build: bool = False,
    explicit_java_home: str | None = None,
    json_out: str | None = None,
) -> int:
    cmd = [sys.executable, str(PURPUR_UPDATER), mode_flag]
    if mc is not None:
        cmd.extend(["--mc", mc])
    if explicit_build is not None:
        cmd.extend(["--build", str(explicit_build)])
    if verify_build:
        cmd.append("--verify-build")
    if explicit_java_home:
        cmd.extend(["--java-home", explicit_java_home])
    if json_out:
        cmd.extend(["--json", json_out])
    return subprocess.run(cmd, cwd=REPO_ROOT).returncode


def fetch_json(url: str, timeout: int = 30) -> dict:
    req = urllib.request.Request(
        url,
        headers={"User-Agent": USER_AGENT, "Accept": "application/json"},
    )
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return json.loads(resp.read().decode("utf-8"))


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as fh:
        for chunk in iter(lambda: fh.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def select_latest_build(mc_version: str, allow_non_stable: bool, explicit_build: int | None = None) -> dict:
    if explicit_build is not None:
        return fetch_json(f"{FILL_BASE}/versions/{mc_version}/builds/{explicit_build}")
    if allow_non_stable:
        return fetch_json(f"{FILL_BASE}/versions/{mc_version}/builds/latest")
    data = fetch_json(f"{FILL_BASE}/versions/{mc_version}")
    builds = data.get("builds") or []
    # Paper Fill v3 lists newest build IDs first.
    for build_id in builds:
        info = fetch_json(f"{FILL_BASE}/versions/{mc_version}/builds/{build_id}")
        if str(info.get("channel", "")).upper() == "STABLE":
            return info
    raise RuntimeError(f"No STABLE Paper build found for {mc_version}; pass --allow-non-stable to inspect others.")


def cmd_discover() -> int:
    proj = fetch_json(FILL_BASE)
    versions_map = proj.get("versions") or {}
    recent: list[str] = []
    for major, vers in versions_map.items():
        if major in ("26.4", "26.3", "26.2", "26.1", "1.21"):
            for v in vers:
                if "-rc" in v or "-pre" in v:
                    continue
                if major == "1.21" and v != "1.21.11":
                    continue
                recent.append(v)
    print(f"{'MC':<10} {'MinJava':<8} {'Support':<12} {'Build':<8} {'Channel':<10} {'Published':<22} JAR")
    for v in recent:
        meta = fetch_json(f"{FILL_BASE}/versions/{v}")
        latest = fetch_json(f"{FILL_BASE}/versions/{v}/builds/latest")
        min_java = meta["version"]["java"]["version"]["minimum"]
        support = meta["version"]["support"]["status"]
        dl = latest["downloads"]["server:default"]
        print(f"{v:<10} {min_java:<8} {support:<12} {latest['id']:<8} {latest['channel']:<10} {latest['time']:<22} {dl['name']}")
    return 0


def check_one(version_dir: Path, allow_non_stable: bool) -> dict:
    meta = json.loads((version_dir / "version.json").read_text(encoding="utf-8"))
    mc = meta["mc_version"]
    current_build = int(meta["paper_build"])
    latest = select_latest_build(mc, allow_non_stable=allow_non_stable)
    latest_build = int(latest["id"])
    dl = latest["downloads"]["server:default"]
    status = "UP_TO_DATE" if latest_build == current_build else ("UPDATE_AVAILABLE" if latest_build > current_build else "AHEAD_OF_UPSTREAM")
    return {
        "mc_version": mc,
        "status": status,
        "current_build": current_build,
        "current_commit": meta["paper_commit"],
        "latest_build": latest_build,
        "latest_channel": latest["channel"],
        "latest_time": latest["time"],
        "latest_jar": dl["name"],
        "latest_sha256": dl["checksums"]["sha256"],
        "latest_url": dl["url"],
        "latest_commit": (latest.get("commits") or [{}])[0].get("sha", ""),
    }


def apply_one(version_dir: Path, allow_non_stable: bool, explicit_build: int | None, verify_build: bool, explicit_java_home: str | None) -> dict:
    meta_path = version_dir / "version.json"
    meta = json.loads(meta_path.read_text(encoding="utf-8"))
    mc = meta["mc_version"]
    target = select_latest_build(mc, allow_non_stable=allow_non_stable, explicit_build=explicit_build)
    build_id = int(target["id"])
    dl = target["downloads"]["server:default"]
    clip_hash = dl["checksums"]["sha256"]
    clip_url = dl["url"]
    clip_name = dl["name"]
    paper_commit = (target.get("commits") or [{}])[0].get("sha") or meta["paper_commit"]

    if build_id == int(meta["paper_build"]) and clip_hash == meta["clip_hash"]:
        print(f"[{mc}] UP_TO_DATE at Paper #{build_id} ({clip_name})")
        return {"mc_version": mc, "status": "UP_TO_DATE", "paper_build": build_id}

    java_home, java_bin, _, detected_major = resolve_jdk(int(meta["java_version"]), explicit_java_home)
    print(f"[{mc}] Updating Paper #{meta['paper_build']} -> #{build_id} ({clip_name}) using JDK {detected_major} ({java_home})")

    work_dir = REPO_ROOT / "work" / mc
    smoke_dir = REPO_ROOT / "smoke" / mc
    work_dir.mkdir(parents=True, exist_ok=True)
    smoke_dir.mkdir(parents=True, exist_ok=True)

    # Back up current metadata and cached jars in memory/path only on failure rollback.
    new_clip = work_dir / f"candidate-{build_id}.jar"
    download_file(clip_url, new_clip, clip_hash, user_agent=USER_AGENT)

    with zipfile.ZipFile(new_clip) as clip:
        vlist = clip.read("META-INF/versions.list").decode("utf-8").strip().split("\t")
        new_server_hash, _, new_server_rel = vlist
        new_server_rel = "versions/" + new_server_rel
        digest, mojang_url, mojang_name = clip.read("META-INF/download-context").decode("utf-8").strip().split("\t")

    cache = smoke_dir / "cache"
    cache.mkdir(parents=True, exist_ok=True)
    mojang_jar = cache / mojang_name
    if not mojang_jar.is_file():
        download_file(mojang_url, mojang_jar, digest, user_agent=USER_AGENT)

    # Extract patched server JAR via Paperclip patchonly
    for stale_dir in (smoke_dir / "versions", smoke_dir / "libraries"):
        if stale_dir.exists():
            shutil.rmtree(stale_dir)
    subprocess.run(
        [str(java_bin), "-Xmx420m", "-Dpaperclip.patchonly=true", "-jar", str(new_clip.resolve())],
        cwd=smoke_dir,
        check=True,
    )
    extracted = smoke_dir / new_server_rel
    actual_srv_hash = sha256_file(extracted)
    if actual_srv_hash != new_server_hash:
        raise ValueError(f"[{mc}] Extracted server hash mismatch: expected {new_server_hash}, got {actual_srv_hash}")

    # Install candidate into work/<mc>/ and test all --fuzz=0 patches
    new_clip.replace(work_dir / "latest-clip.jar")
    shutil.copyfile(extracted, work_dir / "latest.jar")
    for base_name in ("base-paper", "base-extra", "generated"):
        p = work_dir / base_name
        if p.exists():
            shutil.rmtree(p)

    failed = prepare(version_dir, work_dir, java_bin=java_bin, repo_root=REPO_ROOT)
    if failed:
        raise RuntimeError(
            f"[{mc}] Paper #{build_id} patch check failed (--fuzz=0) on {len(failed)} file(s):\n  "
            + "\n  ".join(failed)
        )

    old_build = meta["paper_build"]
    meta["paper_build"] = build_id
    meta["paper_channel"] = target["channel"]
    meta["paper_commit"] = paper_commit
    meta["clip_name"] = clip_name
    meta["clip_hash"] = clip_hash
    meta["clip_url"] = clip_url
    meta["server_jar_rel"] = new_server_rel
    meta["server_hash"] = new_server_hash
    meta["bundle_version_entry"] = f"{mc}/ulyx-{mc}-{build_id}.jar"
    meta_path.write_text(json.dumps(meta, indent=2) + "\n", encoding="utf-8", newline="\n")
    print(f"[{mc}] Updated version.json: Paper #{old_build} -> #{build_id} (all patches applied with --fuzz=0)")

    if verify_build:
        cmd_build = [sys.executable, str(REPO_ROOT / "build.py"), "--mc", mc]
        cmd_test = [sys.executable, str(REPO_ROOT / "test.py"), "--mc", mc]
        if explicit_java_home:
            cmd_build.extend(["--java-home", explicit_java_home])
            cmd_test.extend(["--java-home", explicit_java_home])
        subprocess.run(cmd_build, cwd=REPO_ROOT, check=True)
        subprocess.run(cmd_test, cwd=REPO_ROOT, check=True)

    return {"mc_version": mc, "status": "UPDATED", "old_build": old_build, "paper_build": build_id, "clip_name": clip_name}


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Check or apply upstream Paper updates (delegates to update-purpur.py for Purpur upstreams).")
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--discover", action="store_true", help="List recent upstream versions and latest builds")
    mode.add_argument("--check", action="store_true", help="Check pinned version.json against upstream")
    mode.add_argument("--apply", action="store_true", help="Download, verify --fuzz=0 patches, and update version.json")
    parser.add_argument("--mc", default="all", help="Version folder (e.g. 1.21.11, 26.2) or 'all'")
    parser.add_argument("--build", type=int, default=None, help="Explicit upstream build ID (only with --apply and single --mc)")
    parser.add_argument("--allow-non-stable", action="store_true", help="Consider BETA/ALPHA builds (legacy Paper Fill v3 only)")
    parser.add_argument("--verify-build", action="store_true", help="Run build.py + test.py after applying")
    parser.add_argument("--java-home", default=None, help="Explicit JAVA_HOME override")
    parser.add_argument("--json", default=None, dest="json_out", help="Optional path to write JSON report")
    args = parser.parse_args(argv)

    if args.discover:
        if _is_purpur_upstream(REPO_ROOT):
            return _delegate_purpur("--discover", json_out=args.json_out)
        return cmd_discover()

    versions = discover_versions(REPO_ROOT, args.mc)
    if args.build is not None and len(versions) != 1:
        parser.error("--build requires a single --mc version")

    results: list[dict] = []
    for vdir in versions:
        if _is_purpur_upstream(vdir):
            meta = json.loads((vdir / "version.json").read_text(encoding="utf-8"))
            mc = str(meta["mc_version"])
            if args.allow_non_stable:
                print(f"[{mc}] Note: --allow-non-stable is ignored for Purpur upstream (using result == SUCCESS).", file=sys.stderr)
            mode_flag = "--check" if args.check else "--apply"
            if args.json_out:
                with tempfile.NamedTemporaryFile(suffix=".json", delete=False) as tf:
                    tmp_json = Path(tf.name)
                try:
                    rc = _delegate_purpur(
                        mode_flag,
                        mc=mc,
                        explicit_build=args.build if args.apply else None,
                        verify_build=bool(args.apply and args.verify_build),
                        explicit_java_home=args.java_home,
                        json_out=str(tmp_json),
                    )
                    if rc != 0:
                        return rc
                    results.extend(json.loads(tmp_json.read_text(encoding="utf-8")))
                finally:
                    tmp_json.unlink(missing_ok=True)
            else:
                rc = _delegate_purpur(
                    mode_flag,
                    mc=mc,
                    explicit_build=args.build if args.apply else None,
                    verify_build=bool(args.apply and args.verify_build),
                    explicit_java_home=args.java_home,
                )
                if rc != 0:
                    return rc
            continue

        if args.check:
            r = check_one(vdir, allow_non_stable=args.allow_non_stable)
            print(f"[{r['mc_version']}] {r['status']}: current=#{r['current_build']} latest=#{r['latest_build']} ({r['latest_channel']}, {r['latest_jar']})")
        else:
            r = apply_one(
                vdir,
                allow_non_stable=args.allow_non_stable,
                explicit_build=args.build,
                verify_build=args.verify_build,
                explicit_java_home=args.java_home,
            )
        results.append(r)

    if args.json_out:
        out = Path(args.json_out)
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(results, indent=2) + "\n", encoding="utf-8", newline="\n")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
