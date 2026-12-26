#!/usr/bin/env python3
"""Compile and run the UlyxSpigot 1.21.11 TCP runtime brand & movement probe client.

Can be invoked standalone (`--port <port> --out <dir>`) or interactively by
`tools-sv/bootstrap_evidence.py` (`--interactive`) so console commands (`op`,
`gamemode survival`, `deop`, `forceload`, `setblock`, `tp`, `data get`) are
deterministically synchronized with client packets.
"""
from __future__ import annotations

import argparse
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import zipfile


PROBE_DIR = Path(__file__).resolve().parent
REPO_ROOT = PROBE_DIR.parents[1]


def child_env() -> dict[str, str]:
    env = dict(os.environ)
    env.setdefault('LANG', 'C.UTF-8')
    env.setdefault('LC_ALL', 'C.UTF-8')
    return env


def resolve_server_classpath(server_dir: Path | None = None, mc: str = '1.21.11') -> list[str]:
    """Locate server + library JARs from build tree or unpacked Paperclip workdir."""
    work_source = REPO_ROOT / 'work' / mc / 'source.jar'
    work_api = REPO_ROOT / 'work' / mc / 'new-api.jar'
    smoke_libs = REPO_ROOT / 'smoke' / mc / 'libraries'
    if work_source.is_file() and smoke_libs.is_dir():
        entries = [str(work_source)]
        if work_api.is_file():
            entries.append(str(work_api))
        for helper_name in ('annotations.jar', 'checker.jar', 'bstats-base.jar'):
            helper_jar = REPO_ROOT / 'tools-sv' / helper_name
            if helper_jar.is_file():
                entries.append(str(helper_jar))
        entries.extend(sorted(str(p) for p in smoke_libs.rglob('*.jar')))
        return entries

    if server_dir is not None and server_dir.is_dir():
        ver_jars = sorted(str(p) for p in (server_dir / 'versions').rglob('*.jar')) if (server_dir / 'versions').is_dir() else []
        lib_jars = sorted(str(p) for p in (server_dir / 'libraries').rglob('*.jar')) if (server_dir / 'libraries').is_dir() else []
        if ver_jars and lib_jars:
            return [*ver_jars, *lib_jars]

    raise RuntimeError(
        'Could not locate 1.21.11 server + library classpath in work/source.jar + smoke/libraries '
        f'or server_dir={server_dir}'
    )


def compile_probe_client(classes_dir: Path, server_dir: Path | None = None, mc: str = '1.21.11') -> str:
    classes_dir.mkdir(parents=True, exist_ok=True)
    cp_entries = resolve_server_classpath(server_dir, mc=mc)
    cp_str = os.pathsep.join(cp_entries)
    if (classes_dir / 'BrandMovementProbeClient.class').is_file():
        return os.pathsep.join([str(classes_dir), cp_str])
    client_src = PROBE_DIR / 'BrandMovementProbeClient.java'
    res = subprocess.run(
        [
            'javac',
            '-proc:none',
            '-encoding',
            'UTF-8',
            '--add-modules',
            'jdk.incubator.vector',
            '-nowarn',
            '-cp',
            cp_str,
            '-d',
            str(classes_dir),
            str(client_src),
        ],
        cwd=REPO_ROOT,
        stdin=subprocess.DEVNULL,
        stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT,
        text=True,
        encoding='utf-8',
        errors='replace',
        env=child_env(),
        timeout=120,
    )
    if res.returncode != 0:
        raise RuntimeError(f'Failed to compile BrandMovementProbeClient.java:\n{res.stdout}')
    return os.pathsep.join([str(classes_dir), cp_str])


def build_fail_move_plugin_jar(dst_jar: Path, server_dir: Path | None = None, mc: str = '1.21.11') -> Path:
    """Compile FailMoveProbePlugin.java and package FailMoveProbe.jar for the S20 negative control."""
    cp_entries = resolve_server_classpath(server_dir, mc=mc)
    cp_str = os.pathsep.join(cp_entries)
    plugin_src = PROBE_DIR / 'FailMoveProbePlugin.java'
    with tempfile.TemporaryDirectory(prefix='ulyx-failmove-plugin-') as tmp:
        cls_dir = Path(tmp) / 'classes'
        cls_dir.mkdir(parents=True, exist_ok=True)
        res = subprocess.run(
            [
                'javac',
                '-proc:none',
                '-encoding',
                'UTF-8',
                '-nowarn',
                '-cp',
                cp_str,
                '-d',
                str(cls_dir),
                str(plugin_src),
            ],
            cwd=REPO_ROOT,
            stdin=subprocess.DEVNULL,
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            text=True,
            encoding='utf-8',
            errors='replace',
            env=child_env(),
            timeout=120,
        )
        if res.returncode != 0:
            raise RuntimeError(f'Failed to compile FailMoveProbePlugin.java:\n{res.stdout}')

        dst_jar.parent.mkdir(parents=True, exist_ok=True)
        with zipfile.ZipFile(dst_jar, 'w', zipfile.ZIP_DEFLATED) as zf:
            for cls_file in sorted(cls_dir.rglob('*.class')):
                zf.write(cls_file, cls_file.relative_to(cls_dir).as_posix())
            zf.writestr(
                'plugin.yml',
                "name: FailMoveProbe\nmain: FailMoveProbePlugin\nversion: 1.0.0\napi-version: '1.21'\n",
            )
            zf.writestr(
                'META-INF/MANIFEST.MF',
                'Manifest-Version: 1.0\npaperweight-mappings-namespace: mojang\n\n',
            )
    return dst_jar


def main() -> None:
    parser = argparse.ArgumentParser(description='Run UlyxSpigot 1.21.11 TCP brand & movement probe.')
    parser.add_argument('--host', default='127.0.0.1')
    parser.add_argument('--port', type=int, required=True)
    parser.add_argument('--bot', default='UlyxProbe')
    parser.add_argument('--out', required=True)
    parser.add_argument('--server-dir', default=None)
    parser.add_argument('--classes-dir', default=None)
    parser.add_argument('--interactive', action='store_true')
    parser.add_argument('--movement-only', action='store_true')
    parser.add_argument('--mc', default='1.21.11')
    args = parser.parse_args()

    server_dir = Path(args.server_dir).resolve() if args.server_dir else None
    out_dir = Path(args.out).resolve()

    def run_with_classes(cls_dir: Path) -> int:
        run_cp = compile_probe_client(cls_dir, server_dir=server_dir, mc=args.mc)
        cmd = [
            'java',
            '-Xmx384m',
            '--add-modules',
            'jdk.incubator.vector',
            '-cp',
            run_cp,
            'BrandMovementProbeClient',
            '--host',
            args.host,
            '--port',
            str(args.port),
            '--bot',
            args.bot,
            '--out',
            str(out_dir),
        ]
        if args.interactive:
            cmd.append('--interactive')
        if args.movement_only:
            cmd.append('--movement-only')
        proc = subprocess.run(cmd, cwd=REPO_ROOT, env=child_env())
        return proc.returncode

    if args.classes_dir:
        rc = run_with_classes(Path(args.classes_dir).resolve())
    else:
        with tempfile.TemporaryDirectory(prefix='ulyx-brand-probe-cls-') as tmp:
            rc = run_with_classes(Path(tmp))

    if rc != 0:
        sys.exit(rc)


if __name__ == '__main__':
    main()
