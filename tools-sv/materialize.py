"""Generate pinned Paper inputs locally, then apply a version folder's per-file patches."""
from __future__ import annotations

import hashlib
import json
from pathlib import Path
import shutil
import subprocess
from tempfile import TemporaryDirectory
from zipfile import ZipFile

from jdk_util import download_file, find_patch_binary

SHARED_DEPS = {
    "checker.jar": (
        "org/checkerframework/checker-qual/3.49.5/checker-qual-3.49.5.jar",
        "508c83c62c344f6f7ee28f47b88a8797d6116d043bfd1ca0576c828dd1df2880",
    ),
    "annotations.jar": (
        "org/jetbrains/annotations/26.0.2/annotations-26.0.2.jar",
        "2037be378980d3ba9333e97955f3b2cde392aa124d04ca73ce2eee6657199297",
    ),
    "jsr305.jar": (
        "com/google/code/findbugs/jsr305/3.0.2/jsr305-3.0.2.jar",
        "766ad2a0783f2687962c8ad74ceecc38a28b9f72a2d085ee438b7813e928d0c7",
    ),
    "bstats-base.jar": (
        "org/bstats/bstats-base/3.2.1/bstats-base-3.2.1.jar",
        "ea9af6291004e1e7b1ae820105c48803f513ffdd0229edfd5f2402ea7e8ff9a0",
    ),
}

MAVEN_CENTRAL = "https://repo.maven.apache.org/maven2/"


def ensure_dep(tools_dir: Path, filename: str, artifact: str, expected_sha256: str) -> Path:
    target = tools_dir / filename
    if not target.exists():
        download_file(MAVEN_CENTRAL + artifact, target, expected_sha256)
    actual = hashlib.sha256(target.read_bytes()).hexdigest()
    if actual != expected_sha256:
        raise ValueError(f"Invalid cached dependency {filename}: expected {expected_sha256}, got {actual}")
    return target


def ensure_shared_deps(tools_dir: Path, meta: dict) -> Path:
    for name, (artifact, expected) in SHARED_DEPS.items():
        ensure_dep(tools_dir, name, artifact, expected)
    vf = meta["vineflower"]
    return ensure_dep(tools_dir, vf["jar"], vf["maven"], vf["sha256"])


def prepare(version_dir: Path, work_dir: Path, java_bin: Path | str = "java", repo_root: Path | None = None) -> list[str]:
    """Decompile pinned classes for version_dir and apply --fuzz=0 patches.

    Returns a list of failed patch paths (empty on success). Raises only on fatal setup errors.
    """
    if repo_root is None:
        repo_root = version_dir if (version_dir / "tools-sv").is_dir() else version_dir.parent
    tools_dir = repo_root / "tools-sv"
    meta = json.loads((version_dir / "version.json").read_text(encoding="utf-8"))
    vf_jar = ensure_shared_deps(tools_dir, meta)
    patch_bin = find_patch_binary()

    server_jar = work_dir / "latest.jar"
    if not server_jar.is_file():
        raise FileNotFoundError(f"Missing pinned server JAR: {server_jar}")

    generated = work_dir / "generated"
    if generated.exists():
        shutil.rmtree(generated)
    generated.mkdir(parents=True, exist_ok=True)

    failed_patches: list[str] = []
    with TemporaryDirectory() as patch_tmp:
        ptmp = Path(patch_tmp)
        for group in ("paper", "extra"):
            list_file = version_dir / "lists" / f"{group}.list"
            if not list_file.is_file():
                continue
            names = [line.strip() for line in list_file.read_text(encoding="utf-8").splitlines() if line.strip()]
            name_set = set(names)
            base = work_dir / f"base-{group}"
            if not all((base / (n + ".java")).is_file() for n in name_set):
                with TemporaryDirectory() as tmp:
                    subset = Path(tmp) / "classes.jar"
                    with ZipFile(server_jar) as src, ZipFile(subset, "w") as out:
                        for n in src.namelist():
                            if n.endswith(".class") and n[:-6].split("$")[0] in name_set:
                                out.writestr(n, src.read(n))
                    subprocess.run(
                        [
                            str(java_bin),
                            "-Xmx460m",
                            "-XX:+UseSerialGC",
                            "-jar",
                            str(vf_jar),
                            "--folder",
                            "--thread-count=2",
                            "--indent-string=    ",
                            "--log-level=error",
                            str(subset),
                            str(base),
                        ],
                        check=True,
                    )
            for n in sorted(name_set):
                src_file = base / (n + ".java")
                dest = generated / (n + ".java")
                dest.parent.mkdir(exist_ok=True, parents=True)
                shutil.copyfile(src_file, dest)
                patch_file = version_dir / "patches" / "sources" / (n + ".java.patch")
                if patch_file.is_file():
                    # Normalize patch line endings to LF so Windows CRLF checkouts never break GNU patch.
                    lf_patch = ptmp / (n.replace("/", "_") + ".patch")
                    lf_patch.write_bytes(patch_file.read_bytes().replace(b"\r\n", b"\n"))
                    proc = subprocess.run(
                        [patch_bin, "-s", "--batch", "--fuzz=0", "--binary", str(dest), str(lf_patch)],
                        capture_output=True,
                        text=True,
                    )
                    if proc.returncode != 0:
                        failed_patches.append(patch_file.relative_to(repo_root).as_posix())
    return failed_patches
