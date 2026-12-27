"""Cross-platform JDK discovery and version selection helper for UlyxSpigot."""
from __future__ import annotations

import os
from pathlib import Path
import re
import shutil
import subprocess
from typing import Iterable


_MAJOR_RE = re.compile(r'version\s+"(\d+)(?:\.\d+)*')


def _java_exe_name(tool: str) -> str:
    return f"{tool}.exe" if os.name == "nt" else tool


def parse_java_major(java_bin: str | Path) -> int | None:
    try:
        proc = subprocess.run(
            [str(java_bin), "-version"],
            capture_output=True,
            text=True,
            timeout=10,
        )
    except (OSError, subprocess.TimeoutExpired):
        return None
    text = (proc.stderr or "") + "\n" + (proc.stdout or "")
    m = _MAJOR_RE.search(text)
    if not m:
        return None
    major = int(m.group(1))
    # Legacy "1.8" format safety
    if major == 1:
        m2 = re.search(r'version\s+"1\.(\d+)', text)
        if m2:
            return int(m2.group(1))
    return major


def _candidate_homes(required_major: int, explicit_home: str | None) -> list[Path]:
    candidates: list[Path] = []
    if explicit_home:
        candidates.append(Path(explicit_home))
        return candidates

    for env_key in (
        f"ULYX_JAVA_{required_major}_HOME",
        f"JAVA_HOME_{required_major}_X64",
        f"JAVA_HOME_{required_major}_ARM64",
        "JAVA_HOME",
    ):
        val = os.environ.get(env_key)
        if val:
            candidates.append(Path(val))

    path_java = shutil.which("java")
    if path_java:
        p = Path(path_java).resolve()
        if p.parent.name.lower() == "bin":
            candidates.append(p.parent.parent)

    search_roots: list[Path] = []
    if os.name == "nt":
        for base in (
            r"C:\Program Files\Eclipse Adoptium",
            r"C:\Program Files\Java",
            r"C:\Program Files\Microsoft",
            r"C:\Program Files\Zulu",
        ):
            bp = Path(base)
            if bp.is_dir():
                search_roots.append(bp)
        jdks_dir = Path.home() / ".jdks"
        if jdks_dir.is_dir():
            search_roots.append(jdks_dir)
    else:
        for base in (
            "/usr/lib/jvm",
            "/opt/hostedtoolcache/Java_Temurin-Hotspot_jdk",
            "/Library/Java/JavaVirtualMachines",
        ):
            bp = Path(base)
            if bp.is_dir():
                search_roots.append(bp)

    for root in search_roots:
        for child in sorted(root.iterdir()):
            if child.is_dir():
                candidates.append(child)
                mac_home = child / "Contents" / "Home"
                if mac_home.is_dir():
                    candidates.append(mac_home)
                x64_home = child / "x64"
                if x64_home.is_dir():
                    candidates.append(x64_home)
    return candidates


def resolve_jdk(required_major: int, explicit_home: str | None = None) -> tuple[Path, Path, Path, int]:
    """Return (java_home, java_bin, javac_bin, detected_major).

    Prefers exact major match, otherwise falls back to the lowest major >= required_major.
    """
    seen: set[Path] = set()
    best: tuple[Path, Path, Path, int] | None = None
    for home in _candidate_homes(required_major, explicit_home):
        try:
            resolved = home.resolve()
        except OSError:
            continue
        if resolved in seen:
            continue
        seen.add(resolved)
        java_bin = resolved / "bin" / _java_exe_name("java")
        javac_bin = resolved / "bin" / _java_exe_name("javac")
        if not (java_bin.is_file() and javac_bin.is_file()):
            continue
        major = parse_java_major(java_bin)
        if major is None or major < required_major:
            continue
        if major == required_major:
            return (resolved, java_bin, javac_bin, major)
        if explicit_home:
            return (resolved, java_bin, javac_bin, major)
        if best is None or major < best[3]:
            best = (resolved, java_bin, javac_bin, major)

    if best is not None:
        return best
    raise RuntimeError(
        f"Could not find a JDK >= {required_major} (java + javac). "
        f"Pass --java-home or set ULYX_JAVA_{required_major}_HOME / JAVA_HOME."
    )


def find_patch_binary() -> str:
    if os.name == "nt":
        for candidate in (
            r"C:\Program Files\Git\usr\bin\patch.exe",
            r"C:\Program Files (x86)\Git\usr\bin\patch.exe",
        ):
            if Path(candidate).is_file():
                return candidate
    found = shutil.which("patch")
    if found:
        return found
    raise RuntimeError("GNU patch executable not found on PATH or Git for Windows")


def discover_versions(repo_root: Path, selector: str = "all") -> list[Path]:
    """Discover single-version root version.json or version subdirectories, sorted numerically."""
    root_meta = repo_root / "version.json"
    if root_meta.is_file():
        import json as _json
        mc = str(_json.loads(root_meta.read_text(encoding="utf-8"))["mc_version"])
        if selector in ("all", "."):
            return [repo_root]
        wanted = {s.strip() for s in selector.split(",") if s.strip()}
        if wanted <= {mc, "."}:
            return [repo_root]
        missing = wanted - {mc, "."}
        raise RuntimeError(f"Unknown Minecraft version(s) for single-version branch ({mc}): {', '.join(sorted(missing))}")
    found: list[Path] = []
    for entry in repo_root.iterdir():
        if not entry.is_dir() or entry.name.startswith("."):
            continue
        if (entry / "version.json").is_file():
            found.append(entry)

    def sort_key(p: Path) -> tuple[int, ...]:
        parts: list[int] = []
        for tok in p.name.split("."):
            parts.append(int(tok) if tok.isdigit() else 0)
        return tuple(parts)

    found.sort(key=sort_key)
    if selector == "all":
        if not found:
            raise RuntimeError("No version directories with version.json found")
        return found
    wanted = {s.strip() for s in selector.split(",") if s.strip()}
    selected = [p for p in found if p.name in wanted]
    missing = wanted - {p.name for p in selected}
    if missing:
        raise RuntimeError(f"Unknown Minecraft version(s): {', '.join(sorted(missing))}")
    return selected


def download_file(url: str, dest: Path, expected_sha256: str | None = None, user_agent: str = "UlyxSpigot/0.1.0") -> None:
    import hashlib
    import http.client
    import random
    import time
    import urllib.error
    import urllib.request

    maven_primary = "https://repo.maven.apache.org/maven2/"
    maven_mirror = "https://maven-central.storage-download.googleapis.com/maven2/"
    urls = [url]
    if url.startswith(maven_primary):
        urls.append(maven_mirror + url[len(maven_primary):])

    dest.parent.mkdir(parents=True, exist_ok=True)
    part = dest.with_suffix(dest.suffix + ".part")
    last_err: Exception | None = None
    max_attempts = 6
    for attempt in range(max_attempts):
        # Switch to the official Google Maven Central mirror after early 429/5xx failures.
        active_url = urls[1] if len(urls) > 1 and attempt >= 2 else urls[0]
        try:
            req = urllib.request.Request(active_url, headers={"User-Agent": user_agent})
            with urllib.request.urlopen(req, timeout=180) as resp, part.open("wb") as fh:
                while True:
                    chunk = resp.read(1 << 16)
                    if not chunk:
                        break
                    fh.write(chunk)
            if expected_sha256:
                actual = hashlib.sha256(part.read_bytes()).hexdigest()
                if actual != expected_sha256:
                    part.unlink(missing_ok=True)
                    raise ValueError(f"SHA-256 mismatch for {active_url}: expected {expected_sha256}, got {actual}")
            part.replace(dest)
            return
        except urllib.error.HTTPError as err:
            part.unlink(missing_ok=True)
            last_err = err
            if err.code not in (429, 500, 502, 503, 504) or attempt + 1 >= max_attempts:
                raise
            retry_after_raw = err.headers.get("Retry-After") if err.headers else None
            delay = 1.5 * (2 ** attempt) + random.uniform(0.0, 1.0)
            if retry_after_raw:
                try:
                    delay = max(delay, min(float(retry_after_raw), 30.0))
                except ValueError:
                    pass
            time.sleep(delay)
        except (urllib.error.URLError, TimeoutError, http.client.IncompleteRead) as err:
            part.unlink(missing_ok=True)
            last_err = err
            if attempt + 1 >= max_attempts:
                raise
            time.sleep(1.5 * (2 ** attempt) + random.uniform(0.0, 1.0))
    if last_err is not None:
        raise last_err
