#!/usr/bin/env python3
"""Check and apply upstream Purpur updates via Purpur API v2.

Uses Python standard library only. Queries https://api.purpurmc.org/v2/purpur
with an explicit User-Agent.
"""
from __future__ import annotations

import argparse
from datetime import datetime, timezone
import hashlib
import http.client
import json
from pathlib import Path
import random
import shutil
import subprocess
import sys
import time
import urllib.error
import urllib.request
import zipfile

REPO_ROOT = Path(__file__).resolve().parent
sys.path.insert(0, str(REPO_ROOT / "tools-sv"))

from jdk_util import discover_versions, download_file, resolve_jdk
from materialize import prepare

PURPUR_BASE = "https://api.purpurmc.org/v2/purpur"
USER_AGENT = "UlyxSpigot/0.1.0 (https://github.com/HardestCockEver/UlyxSpigot)"
TRANSIENT_HTTP_CODES = {429, 500, 502, 503, 504}


def fetch_json(url: str, timeout: int = 30, max_attempts: int = 4) -> dict:
    last_err: Exception | None = None
    for attempt in range(max_attempts):
        req = urllib.request.Request(
            url,
            headers={"User-Agent": USER_AGENT, "Accept": "application/json"},
        )
        try:
            with urllib.request.urlopen(req, timeout=timeout) as resp:
                return json.loads(resp.read().decode("utf-8"))
        except urllib.error.HTTPError as err:
            last_err = err
            if err.code not in TRANSIENT_HTTP_CODES or attempt + 1 >= max_attempts:
                raise
            retry_after_raw = err.headers.get("Retry-After") if err.headers else None
            delay = 1.5 * (2 ** attempt) + random.uniform(0.0, 0.75)
            if retry_after_raw:
                try:
                    delay = max(delay, min(float(retry_after_raw), 30.0))
                except ValueError:
                    pass
            time.sleep(delay)
        except (urllib.error.URLError, TimeoutError, http.client.IncompleteRead) as err:
            last_err = err
            if attempt + 1 >= max_attempts:
                raise
            time.sleep(1.5 * (2 ** attempt) + random.uniform(0.0, 0.75))
    assert last_err is not None
    raise last_err


def digest_file(path: Path, algorithm: str) -> str:
    h = hashlib.new(algorithm)
    with path.open("rb") as fh:
        for chunk in iter(lambda: fh.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def sha256_file(path: Path) -> str:
    return digest_file(path, "sha256")


def md5_file(path: Path) -> str:
    return digest_file(path, "md5")


def format_timestamp_iso(ts_ms: int | float | None) -> str:
    if ts_ms is None:
        return ""
    try:
        return datetime.fromtimestamp(float(ts_ms) / 1000.0, tz=timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
    except (ValueError, OSError, OverflowError):
        return ""


def extract_commit(build_info: dict, fallback: str = "") -> str:
    commits = build_info.get("commits") or []
    if not isinstance(commits, list) or not commits:
        return fallback
    best_hash = ""
    best_key = (-1, -1)
    for idx, entry in enumerate(commits):
        if not isinstance(entry, dict):
            continue
        commit_hash = str(entry.get("hash") or "").strip()
        if not commit_hash:
            continue
        try:
            ts = int(entry.get("timestamp") or 0)
        except (ValueError, TypeError):
            ts = 0
        key = (ts, idx)
        if key >= best_key:
            best_key = key
            best_hash = commit_hash
    return best_hash or fallback


def select_builds(mc_version: str, explicit_build: int | None = None) -> tuple[dict, dict]:
    """Return (latest_build_info, target_build_info).

    When explicit_build is omitted, latest_build_info corresponds to
    builds.latest and target_build_info is the newest build with result SUCCESS.
    """
    if explicit_build is not None:
        info = fetch_json(f"{PURPUR_BASE}/{mc_version}/{explicit_build}")
        return info, info

    data = fetch_json(f"{PURPUR_BASE}/{mc_version}")
    builds = data.get("builds") or {}
    latest_raw = builds.get("latest")
    if latest_raw is None or not str(latest_raw).isdigit():
        raise RuntimeError(f"Purpur API returned no valid builds.latest for {mc_version}: {builds!r}")
    latest_id = int(latest_raw)
    latest_info = fetch_json(f"{PURPUR_BASE}/{mc_version}/{latest_id}")
    if str(latest_info.get("result", "")).upper() == "SUCCESS":
        return latest_info, latest_info

    all_ids = sorted(
        {int(b) for b in (builds.get("all") or []) if str(b).isdigit() and int(b) != latest_id},
        reverse=True,
    )
    for build_id in all_ids:
        info = fetch_json(f"{PURPUR_BASE}/{mc_version}/{build_id}")
        if str(info.get("result", "")).upper() == "SUCCESS":
            return latest_info, info
    raise RuntimeError(f"No SUCCESS Purpur build found for {mc_version} (builds.latest=#{latest_id} result={latest_info.get('result')})")


def cmd_discover(json_out: str | None = None) -> int:
    root = fetch_json(PURPUR_BASE)
    versions = root.get("versions") or []
    selected = [str(v) for v in versions if v == "1.21.11" or str(v).startswith("26.")]
    rows: list[dict] = []
    print(f"{'MC':<10} {'Latest':<8} {'Result':<10} {'Published':<22} {'Commit':<14} {'MD5':<34} JAR")
    for v in selected:
        info = fetch_json(f"{PURPUR_BASE}/{v}")
        builds = info.get("builds") or {}
        latest_raw = builds.get("latest")
        if latest_raw is None or not str(latest_raw).isdigit():
            continue
        latest_id = int(latest_raw)
        detail = fetch_json(f"{PURPUR_BASE}/{v}/{latest_id}")
        result = str(detail.get("result") or "")
        commit = extract_commit(detail, "")
        md5 = str(detail.get("md5") or "").lower()
        published = format_timestamp_iso(detail.get("timestamp"))
        jar_name = f"purpur-{v}-{latest_id}.jar"
        rows.append(
            {
                "mc_version": v,
                "latest_build": latest_id,
                "result": result,
                "timestamp": published,
                "commit": commit,
                "md5": md5,
                "jar": jar_name,
                "url": f"{PURPUR_BASE}/{v}/{latest_id}/download",
            }
        )
        print(f"{v:<10} {latest_id:<8} {result:<10} {published:<22} {commit[:12]:<14} {md5:<34} {jar_name}")
    if json_out:
        out = Path(json_out)
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(rows, indent=2) + "\n", encoding="utf-8", newline="\n")
    return 0


def check_one(version_dir: Path) -> dict:
    meta = json.loads((version_dir / "version.json").read_text(encoding="utf-8"))
    mc = str(meta["mc_version"])
    if "purpur_build" not in meta:
        raise KeyError(f"[{mc}] version.json is missing required 'purpur_build' field")
    current_build = int(meta["purpur_build"])
    latest_info, success_info = select_builds(mc)
    latest_build = int(latest_info["build"])
    latest_result = str(latest_info.get("result") or "")
    success_build = int(success_info["build"])
    success_result = str(success_info.get("result") or "")
    if success_build == current_build:
        status = "UP_TO_DATE"
    elif success_build > current_build:
        status = "UPDATE_AVAILABLE"
    else:
        status = "AHEAD_OF_UPSTREAM"
    return {
        "mc_version": mc,
        "upstream": "purpur",
        "status": status,
        "current_build": current_build,
        "current_commit": str(meta.get("purpur_commit") or ""),
        "latest_build": latest_build,
        "latest_result": latest_result,
        "latest_success_build": success_build,
        "latest_success_result": success_result,
        "latest_time": format_timestamp_iso(success_info.get("timestamp")),
        "latest_md5": str(success_info.get("md5") or "").lower(),
        "latest_jar": f"purpur-{mc}-{success_build}.jar",
        "latest_url": f"{PURPUR_BASE}/{mc}/{success_build}/download",
        "latest_commit": extract_commit(success_info, ""),
    }


def _restore_file(backup: Path, target: Path) -> None:
    if backup.is_file():
        backup.replace(target)
    elif target.is_file():
        target.unlink(missing_ok=True)


def apply_one(
    version_dir: Path,
    explicit_build: int | None,
    verify_build: bool,
    explicit_java_home: str | None,
) -> dict:
    meta_path = version_dir / "version.json"
    meta = json.loads(meta_path.read_text(encoding="utf-8"))
    mc = str(meta["mc_version"])
    if "purpur_build" not in meta:
        raise KeyError(f"[{mc}] version.json is missing required 'purpur_build' field")
    current_build = int(meta["purpur_build"])

    _, target = select_builds(mc, explicit_build=explicit_build)
    build_id = int(target["build"])
    result = str(target.get("result") or "")
    if explicit_build is not None and result.upper() != "SUCCESS":
        print(f"[{mc}] WARNING: explicit Purpur build #{build_id} has result={result!r}", file=sys.stderr)

    expected_md5 = str(target.get("md5") or "").strip().lower()
    if not expected_md5:
        raise RuntimeError(f"[{mc}] Purpur API v2 build #{build_id} is missing 'md5' checksum")
    clip_name = f"purpur-{mc}-{build_id}.jar"
    clip_url = f"{PURPUR_BASE}/{mc}/{build_id}/download"
    purpur_commit = extract_commit(target, str(meta.get("purpur_commit") or ""))

    pinned_md5 = str(meta.get("clip_md5") or "").strip().lower()
    if build_id == current_build and (not pinned_md5 or expected_md5 == pinned_md5):
        print(f"[{mc}] UP_TO_DATE at Purpur #{build_id} ({clip_name})")
        return {
            "mc_version": mc,
            "upstream": "purpur",
            "status": "UP_TO_DATE",
            "purpur_build": build_id,
            "clip_name": clip_name,
        }

    java_home, java_bin, _, detected_major = resolve_jdk(int(meta["java_version"]), explicit_java_home)
    print(f"[{mc}] Updating Purpur #{current_build} -> #{build_id} ({clip_name}) using JDK {detected_major} ({java_home})")

    work_dir = REPO_ROOT / "work" / mc
    smoke_dir = REPO_ROOT / "smoke" / mc
    work_dir.mkdir(parents=True, exist_ok=True)
    smoke_dir.mkdir(parents=True, exist_ok=True)

    new_clip = work_dir / f"candidate-{build_id}.jar"
    try:
        download_file(clip_url, new_clip, expected_sha256=None, user_agent=USER_AGENT)
        actual_md5 = md5_file(new_clip).lower()
        if actual_md5 != expected_md5:
            raise ValueError(
                f"[{mc}] MD5 mismatch for {clip_url}: expected {expected_md5}, got {actual_md5}"
            )
        clip_hash = sha256_file(new_clip)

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
            raise ValueError(
                f"[{mc}] Extracted server hash mismatch: expected {new_server_hash}, got {actual_srv_hash}"
            )

        clip_dest = work_dir / "latest-clip.jar"
        server_dest = work_dir / "latest.jar"
        clip_bak = work_dir / "latest-clip.jar.bak"
        server_bak = work_dir / "latest.jar.bak"
        clip_bak.unlink(missing_ok=True)
        server_bak.unlink(missing_ok=True)
        if clip_dest.is_file():
            shutil.copy2(clip_dest, clip_bak)
        if server_dest.is_file():
            shutil.copy2(server_dest, server_bak)

        try:
            new_clip.replace(clip_dest)
            shutil.copyfile(extracted, server_dest)
            for base_name in ("base-paper", "base-extra", "generated"):
                p = work_dir / base_name
                if p.exists():
                    shutil.rmtree(p)

            failed = prepare(version_dir, work_dir, java_bin=java_bin, repo_root=REPO_ROOT)
            if failed:
                raise RuntimeError(
                    f"[{mc}] Purpur #{build_id} patch check failed (--fuzz=0) on {len(failed)} file(s):\n  "
                    + "\n  ".join(failed)
                )
        except Exception:
            _restore_file(clip_bak, clip_dest)
            _restore_file(server_bak, server_dest)
            for base_name in ("base-paper", "base-extra", "generated"):
                p = work_dir / base_name
                if p.exists():
                    shutil.rmtree(p)
            raise
        else:
            clip_bak.unlink(missing_ok=True)
            server_bak.unlink(missing_ok=True)
    finally:
        new_clip.unlink(missing_ok=True)

    meta["upstream"] = "purpur"
    meta["purpur_build"] = build_id
    meta["purpur_commit"] = purpur_commit
    meta["clip_name"] = clip_name
    meta["clip_hash"] = clip_hash
    meta["clip_md5"] = expected_md5
    meta["clip_url"] = clip_url
    meta["server_jar_rel"] = new_server_rel
    meta["server_hash"] = new_server_hash
    meta["bundle_version_entry"] = f"{mc}/ulyx-{mc}-{build_id}.jar"
    meta_path.write_text(json.dumps(meta, indent=2) + "\n", encoding="utf-8", newline="\n")
    print(f"[{mc}] Updated version.json: Purpur #{current_build} -> #{build_id} (all patches applied with --fuzz=0)")

    if verify_build:
        cmd_build = [sys.executable, str(REPO_ROOT / "build.py"), "--mc", mc]
        cmd_test = [sys.executable, str(REPO_ROOT / "test.py"), "--mc", mc]
        if explicit_java_home:
            cmd_build.extend(["--java-home", explicit_java_home])
            cmd_test.extend(["--java-home", explicit_java_home])
        subprocess.run(cmd_build, cwd=REPO_ROOT, check=True)
        subprocess.run(cmd_test, cwd=REPO_ROOT, check=True)

    return {
        "mc_version": mc,
        "upstream": "purpur",
        "status": "UPDATED",
        "old_build": current_build,
        "purpur_build": build_id,
        "purpur_commit": purpur_commit,
        "clip_name": clip_name,
        "clip_md5": expected_md5,
        "clip_hash": clip_hash,
    }


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Check or apply upstream Purpur updates via Purpur API v2.")
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--discover", action="store_true", help="List recent Purpur versions (1.21.11, 26.*) and latest builds")
    mode.add_argument("--check", action="store_true", help="Check pinned version.json against Purpur API v2")
    mode.add_argument("--apply", action="store_true", help="Download, verify MD5 + --fuzz=0 patches, and update version.json")
    parser.add_argument("--mc", default="all", help="Version selector (e.g. 1.21.11, 26.2) or 'all'")
    parser.add_argument("--build", type=int, default=None, help="Explicit Purpur build ID (only with --apply and single --mc)")
    parser.add_argument("--verify-build", action="store_true", help="Run build.py + test.py after applying")
    parser.add_argument("--java-home", default=None, help="Explicit JAVA_HOME override")
    parser.add_argument("--json", default=None, dest="json_out", help="Optional path to write JSON report")
    args = parser.parse_args(argv)

    if args.discover:
        return cmd_discover(json_out=args.json_out)

    versions = discover_versions(REPO_ROOT, args.mc)
    if args.build is not None and len(versions) != 1:
        parser.error("--build requires a single --mc version")

    results: list[dict] = []
    for vdir in versions:
        if args.check:
            r = check_one(vdir)
            suffix = ""
            if r["latest_build"] != r["latest_success_build"]:
                suffix = f"; builds.latest=#{r['latest_build']} ({r['latest_result']})"
            print(
                f"[{r['mc_version']}] {r['status']}: current=#{r['current_build']} "
                f"latest=#{r['latest_success_build']} ({r['latest_success_result']}, {r['latest_jar']}){suffix}"
            )
        else:
            r = apply_one(
                vdir,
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
