#!/usr/bin/env python3
"""Collect full bootstrap, CLI, console, status-ping, and error evidence for UlyxSpigot.

Each scenario executes inside an isolated tempfile.TemporaryDirectory().
EULA acceptance is written solely inside disposable temporary directories on the
runner for Scenarios D and E and is never written to the repository workspace.
"""
from __future__ import annotations

import argparse
from collections.abc import Callable
import fnmatch
import hashlib
import json
import math
import os
from pathlib import Path
import re
import shutil
import socket
import struct
import subprocess
import sys
import tempfile
import threading
import time
import zipfile


REPO_ROOT = Path(__file__).resolve().parents[1]
EXPECTED_VERSION = (REPO_ROOT / 'VERSION').read_text(encoding='utf-8').strip()
MC_PROTOCOLS = {
    '1.21.11': 774,
    '26.2': 776,
}
TARGET_MC = '1.21.11'

DONE_RE = re.compile(r'Done \(\d+(?:[.,]\d+)?s\)!')
PAPER_CI_RE = re.compile(r'paper', re.IGNORECASE)
PAPER_WORD_RE = re.compile(r'\bPaper\b')

LATEST_LOG_PREFIX_RE = re.compile(
    r'^\[(\d{2}:\d{2}:\d{2})\]\s+\[([^\]]+)\]:\s*(?:\[([^\]]+)\]\s*)?(.*)$'
)
CONSOLE_LOG_PREFIX_RE = re.compile(
    r'^\[(\d{2}:\d{2}:\d{2}\s+[A-Z]+)\]:\s*(?:\[([^\]]+)\]\s*)?(.*)$'
)

SCAN_PATTERNS = (
    'A-*',
    'B-*',
    'C-*',
    'D-*.log',
    'D-*.txt',
    'D-*.json',
    'E-*',
)

PROBE_DIAGNOSTIC_FILES = (
    'D-brand-probe.log',
    'D-movement.txt',
)

ENTITY_POS_RE = re.compile(
    r'has the following entity data:\s*\[\s*([-+0-9.eE]+)d\s*,\s*([-+0-9.eE]+)d\s*,\s*([-+0-9.eE]+)d\s*\]'
)
DOUBLE_MAX_STR = '1.7976931348623157E308'


def base_java_cmd(abs_jar: Path, *extra_args: str) -> list[str]:
    return [
        'java',
        '--add-modules',
        'jdk.incubator.vector',
        '-Xmx1024m',
        '-Dulyxspigot.metrics.test=true',
        '-jar',
        str(abs_jar),
        *extra_args,
    ]


def child_env() -> dict[str, str]:
    env = dict(os.environ)
    env.setdefault('LANG', 'C.UTF-8')
    env.setdefault('LC_ALL', 'C.UTF-8')
    return env


def git_commit_sha() -> str:
    try:
        out = subprocess.check_output(
            ['git', 'rev-parse', 'HEAD'],
            cwd=REPO_ROOT,
            text=True,
            stderr=subprocess.DEVNULL,
        ).strip()
        if out:
            return out
    except Exception:
        pass
    return os.environ.get('GITHUB_SHA', 'unknown')


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open('rb') as f:
        while True:
            chunk = f.read(1024 * 1024)
            if not chunk:
                break
            h.update(chunk)
    return h.hexdigest()


def pick_free_port() -> int:
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
        sock.bind(('127.0.0.1', 0))
        return int(sock.getsockname()[1])


def pack_varint(value: int) -> bytes:
    if value < 0:
        value &= 0xFFFFFFFF
    out = bytearray()
    while True:
        byte = value & 0x7F
        value >>= 7
        if value:
            out.append(byte | 0x80)
        else:
            out.append(byte)
            break
    return bytes(out)


def unpack_varint_from_bytes(buf: bytes, offset: int = 0) -> tuple[int, int]:
    num_read = 0
    result = 0
    while True:
        if offset >= len(buf):
            raise EOFError('Truncated VarInt in packet buffer')
        byte = buf[offset]
        offset += 1
        result |= (byte & 0x7F) << (7 * num_read)
        num_read += 1
        if num_read > 5:
            raise ValueError('VarInt exceeds 5 bytes')
        if (byte & 0x80) == 0:
            return result, offset


def recv_exact(sock: socket.socket, size: int) -> bytes:
    buf = bytearray()
    while len(buf) < size:
        chunk = sock.recv(size - len(buf))
        if not chunk:
            raise EOFError(f'Socket EOF after {len(buf)}/{size} bytes')
        buf.extend(chunk)
    return bytes(buf)


def recv_varint(sock: socket.socket) -> int:
    num_read = 0
    result = 0
    while True:
        byte = recv_exact(sock, 1)[0]
        result |= (byte & 0x7F) << (7 * num_read)
        num_read += 1
        if num_read > 5:
            raise ValueError('VarInt exceeds 5 bytes')
        if (byte & 0x80) == 0:
            return result


def frame_mc_packet(packet_id: int, payload: bytes = b'') -> bytes:
    body = pack_varint(packet_id) + payload
    return pack_varint(len(body)) + body


def query_status_ping(host: str, port: int, timeout: float = 15.0) -> str:
    """Perform a pure-Python Minecraft Server List Ping (handshake state=1 + status 0x00)."""
    last_err: Exception | None = None
    host_bytes = host.encode('utf-8')
    handshake_payload = (
        pack_varint(MC_PROTOCOLS.get(TARGET_MC, 774))
        + pack_varint(len(host_bytes))
        + host_bytes
        + struct.pack('>H', port)
        + pack_varint(1)  # Next state = 1 (Status)
    )
    handshake_pkt = frame_mc_packet(0x00, handshake_payload)
    status_req_pkt = frame_mc_packet(0x00, b'')
    ping_payload = struct.pack('>q', int(time.time() * 1000))
    ping_pkt = frame_mc_packet(0x01, ping_payload)

    for attempt in range(1, 6):
        try:
            with socket.create_connection((host, port), timeout=timeout) as sock:
                sock.settimeout(timeout)
                sock.sendall(handshake_pkt + status_req_pkt)

                pkt_len = recv_varint(sock)
                pkt_buf = recv_exact(sock, pkt_len)
                pkt_id, offset = unpack_varint_from_bytes(pkt_buf, 0)
                if pkt_id != 0x00:
                    raise RuntimeError(f'Expected Status Response packet 0x00, got 0x{pkt_id:02x}')
                str_len, offset = unpack_varint_from_bytes(pkt_buf, offset)
                end = offset + str_len
                if end > len(pkt_buf):
                    raise EOFError(f'Status JSON truncated: need {str_len} bytes, have {len(pkt_buf) - offset}')
                raw_json = pkt_buf[offset:end].decode('utf-8')

                # Complete standard ping/pong handshake so the server closes the status channel cleanly.
                try:
                    sock.sendall(ping_pkt)
                    pong_len = recv_varint(sock)
                    _ = recv_exact(sock, pong_len)
                except Exception:
                    pass

                parsed = json.loads(raw_json)
                if 'version' not in parsed or 'name' not in parsed['version'] or 'protocol' not in parsed['version']:
                    raise RuntimeError(f'Status Ping JSON missing version fields: {raw_json}')
                return raw_json
        except Exception as err:
            last_err = err
            time.sleep(0.5 * attempt)

    raise RuntimeError(f'Failed Minecraft Status Ping against {host}:{port}: {last_err}')


def resolve_brand_probe_hook() -> tuple[str, list[str], Path] | None:
    """Locate optional S16 brand_probe entrypoint if present."""
    probe_dir = REPO_ROOT / 'tools-sv' / 'brand_probe'
    py_entry = probe_dir / 'run_probe.py'
    mjs_entry = probe_dir / 'probe.mjs'
    alt_mjs_entry = REPO_ROOT / 'tools-sv' / 'probe.mjs'

    if py_entry.is_file():
        return ('python', [sys.executable, str(py_entry), '--mc', TARGET_MC], probe_dir)
    if mjs_entry.is_file():
        return ('node', ['node', str(mjs_entry)], probe_dir)
    if alt_mjs_entry.is_file():
        return ('node', ['node', str(alt_mjs_entry)], alt_mjs_entry.parent)
    return None


def prepare_brand_probe_deps(hook: tuple[str, list[str], Path] | None) -> None:
    """Install probe dependencies before booting the server if S16 added a package.json/requirements.txt."""
    if hook is None:
        return
    kind, _, probe_dir = hook
    if kind == 'node' and (probe_dir / 'package.json').is_file() and not (probe_dir / 'node_modules').is_dir():
        npm_cmd = ['npm', 'ci', '--no-audit', '--no-fund'] if (probe_dir / 'package-lock.json').is_file() else [
            'npm', 'install', '--no-audit', '--no-fund'
        ]
        print(f'[probe] Installing Node dependencies in {probe_dir}...', flush=True)
        subprocess.run(npm_cmd, cwd=probe_dir, check=True, env=child_env(), timeout=300)
    elif kind == 'python' and (probe_dir / 'requirements.txt').is_file():
        print(f'[probe] Installing Python requirements in {probe_dir}...', flush=True)
        subprocess.run(
            [sys.executable, '-m', 'pip', 'install', '-q', '-r', str(probe_dir / 'requirements.txt')],
            cwd=probe_dir,
            check=True,
            env=child_env(),
            timeout=300,
        )


def run_scenario_a(abs_jar: Path, out_dir: Path) -> str:
    print('[Scenario A] Running --version...', flush=True)
    with tempfile.TemporaryDirectory(prefix='ulyx-ev-A-') as tmp:
        res = subprocess.run(
            base_java_cmd(abs_jar, '--nogui', '--version'),
            cwd=tmp,
            stdin=subprocess.DEVNULL,
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            text=True,
            encoding='utf-8',
            errors='replace',
            env=child_env(),
            timeout=180,
        )
    (out_dir / 'A-version.txt').write_text(res.stdout, encoding='utf-8')
    if res.returncode != 0:
        raise RuntimeError(f'Scenario A (--version) exited with {res.returncode}:\n{res.stdout}')
    non_empty = [ln.strip() for ln in res.stdout.splitlines() if ln.strip()]
    last_line = non_empty[-1] if non_empty else ''
    return last_line


def run_scenario_b(abs_jar: Path, out_dir: Path) -> None:
    print('[Scenario B] Running --help...', flush=True)
    with tempfile.TemporaryDirectory(prefix='ulyx-ev-B-') as tmp:
        res = subprocess.run(
            base_java_cmd(abs_jar, '--nogui', '--help'),
            cwd=tmp,
            stdin=subprocess.DEVNULL,
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            text=True,
            encoding='utf-8',
            errors='replace',
            env=child_env(),
            timeout=180,
        )
    (out_dir / 'B-help.txt').write_text(res.stdout, encoding='utf-8')
    if res.returncode != 0:
        raise RuntimeError(f'Scenario B (--help) exited with {res.returncode}:\n{res.stdout}')


def run_scenario_c(abs_jar: Path, out_dir: Path) -> None:
    print('[Scenario C] Running first start without eula.txt...', flush=True)
    with tempfile.TemporaryDirectory(prefix='ulyx-ev-C-') as tmp:
        tmp_path = Path(tmp)
        res = subprocess.run(
            base_java_cmd(abs_jar, '--nogui'),
            cwd=tmp_path,
            stdin=subprocess.DEVNULL,
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            text=True,
            encoding='utf-8',
            errors='replace',
            env=child_env(),
            timeout=180,
        )
        (out_dir / 'C-first-start.log').write_text(res.stdout, encoding='utf-8')
        latest = tmp_path / 'logs' / 'latest.log'
        if latest.is_file():
            shutil.copyfile(latest, out_dir / 'C-latest.log')


def parse_probe_kv(line: str) -> tuple[str, dict[str, str]]:
    idx = line.find('PROBE_')
    clean = line[idx:].strip() if idx >= 0 else line.strip()
    parts = clean.split()
    if not parts:
        return '', {}
    kv: dict[str, str] = {}
    for tok in parts[1:]:
        if '=' in tok:
            k, v = tok.split('=', 1)
            kv[k] = v
    return parts[0], kv


def wait_for_server_line(
    cond: threading.Condition,
    captured: list[tuple[float, str]],
    is_eof: Callable[[], bool],
    start_idx: int,
    predicate: Callable[[str], bool],
    timeout_sec: float,
    description: str,
) -> tuple[int, str]:
    deadline = time.monotonic() + timeout_sec
    idx = start_idx
    with cond:
        while True:
            while idx < len(captured):
                _, ln = captured[idx]
                idx += 1
                if predicate(ln):
                    return idx, ln
            now = time.monotonic()
            if is_eof() or now >= deadline:
                tail = ''.join(l for _, l in captured[-40:])
                raise RuntimeError(
                    f'Timed out waiting for server console {description} (eof={is_eof()}):\n{tail}'
                )
            cond.wait(timeout=min(0.25, deadline - now))


def execute_interactive_probe_session(
    hook_cmd: list[str],
    port: int,
    out_dir: Path,
    server_dir: Path,
    classes_dir: Path,
    server_stdin: object,
    cond: threading.Condition,
    captured: list[tuple[float, str]],
    is_eof: Callable[[], bool],
    login_search_idx: int,
    collect_brand_and_version: bool,
    bot_name: str = 'UlyxProbe',
) -> dict[str, object]:
    """Run synchronized TCP client bot + server console session for brand, /version, and S20 movement."""
    cmd = [
        *hook_cmd,
        '--port',
        str(port),
        '--bot',
        bot_name,
        '--out',
        str(out_dir.resolve()),
        '--server-dir',
        str(server_dir.resolve()),
        '--classes-dir',
        str(classes_dir.resolve()),
        '--interactive',
    ]
    if not collect_brand_and_version:
        cmd.append('--movement-only')

    probe_proc = subprocess.Popen(
        cmd,
        cwd=REPO_ROOT,
        stdin=subprocess.PIPE,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        text=True,
        encoding='utf-8',
        errors='replace',
        bufsize=1,
        env=child_env(),
    )

    diag_lines: list[str] = []

    def stderr_reader() -> None:
        assert probe_proc.stderr is not None
        for ln in probe_proc.stderr:
            diag_lines.append(ln)

    err_thread = threading.Thread(target=stderr_reader, name='probe-stderr', daemon=True)
    err_thread.start()

    def read_probe_event(expected_prefix: str) -> dict[str, str]:
        assert probe_proc.stdout is not None
        while True:
            ln = probe_proc.stdout.readline()
            if not ln:
                err_thread.join(timeout=3)
                raise RuntimeError(
                    f'Probe exited prematurely waiting for {expected_prefix} '
                    f'(rc={probe_proc.poll()}):\n{"".join(diag_lines)}'
                )
            diag_lines.append(f'[stdout] {ln}')
            tag, kv = parse_probe_kv(ln)
            if tag == expected_prefix:
                return kv

    def send_probe_cmd(line: str) -> None:
        assert probe_proc.stdin is not None
        diag_lines.append(f'[stdin] {line}\n')
        probe_proc.stdin.write(line + '\n')
        probe_proc.stdin.flush()

    def send_server_cmds(*lines: str) -> int:
        with cond:
            mark = len(captured)
        for c in lines:
            server_stdin.write(c + '\n')  # type: ignore[attr-defined]
        server_stdin.flush()  # type: ignore[attr-defined]
        return mark

    try:
        ready_kv = read_probe_event('PROBE_READY')
        wait_for_server_line(
            cond,
            captured,
            is_eof,
            login_search_idx,
            lambda ln: f'{bot_name}[' in ln and 'logged in with entity id' in ln,
            timeout_sec=30.0,
            description=f'{bot_name} login confirmation',
        )

        spawn_x = float(ready_kv['spawnX'])
        spawn_y = float(ready_kv['spawnY'])
        spawn_z = float(ready_kv['spawnZ'])
        brand_value = ready_kv.get('brand', '')
        ingame_ver_lines = 0

        if collect_brand_and_version:
            mark = send_server_cmds(f'op {bot_name}')
            wait_for_server_line(
                cond,
                captured,
                is_eof,
                mark,
                lambda ln: f'Made {bot_name} a server operator' in ln or 'already is an operator' in ln,
                timeout_sec=20.0,
                description=f'op {bot_name}',
            )
            send_probe_cmd('RUN_INGAME_VERSION')
            ver_kv = read_probe_event('PROBE_VERSION_DONE')
            ingame_ver_lines = int(ver_kv['lines'])

        bx = int(math.floor(spawn_x))
        by = int(math.floor(spawn_y))
        bz = int(math.floor(spawn_z))
        floor_y = max(-63, by - 1)
        start_x = bx + 0.5
        start_y = float(by)
        start_z = bz + 0.5
        jump_target_x = start_x + 60.0
        wrong_target_x = start_x - 2.0

        # Step 1: 60-block horizontal jump in 1 packet (Survival, non-OP, flat ground)
        send_probe_cmd('QUERY_TP_COUNT')
        tp0 = int(read_probe_event('PROBE_TP_COUNT')['tpCount'])
        mark = send_server_cmds(
            f'forceload add {bx - 32} {bz - 32} {bx + 96} {bz + 32}',
            f'fill {bx - 4} {floor_y} {bz - 2} {bx + 70} {floor_y} {bz + 2} minecraft:grass_block',
            f'fill {bx - 4} {by} {bz - 2} {bx + 70} {by + 2} {bz + 2} minecraft:air',
            f'gamemode survival {bot_name}',
            f'deop {bot_name}',
            f'tp {bot_name} {start_x:.1f} {start_y:.1f} {start_z:.1f} 0 0',
        )
        wait_for_server_line(
            cond,
            captured,
            is_eof,
            mark,
            lambda ln: f'Teleported {bot_name} to' in ln,
            timeout_sec=30.0,
            description='teleport before jump60',
        )
        send_probe_cmd(
            f'STEP_MOVE label=jump60 afterTpCount={tp0} '
            f'startX={start_x:.1f} startY={start_y:.1f} startZ={start_z:.1f} '
            f'targetX={jump_target_x:.1f} targetY={start_y:.1f} targetZ={start_z:.1f}'
        )
        jump_kv = read_probe_event('PROBE_MOVE_DONE')

        mark = send_server_cmds(f'data get entity {bot_name} Pos')
        _, jump_pos_line = wait_for_server_line(
            cond,
            captured,
            is_eof,
            mark,
            lambda ln: ENTITY_POS_RE.search(ln) is not None,
            timeout_sec=15.0,
            description='entity Pos after jump60',
        )
        m_jump = ENTITY_POS_RE.search(jump_pos_line)
        assert m_jump is not None
        jump_server_pos = (float(m_jump.group(1)), float(m_jump.group(2)), float(m_jump.group(3)))

        # Step 2: Lateral move (-2.0 blocks) across a 1-block ground obstacle at (bx - 1, by, bz)
        tp1 = int(jump_kv['tpCount'])
        mark = send_server_cmds(
            f'setblock {bx - 1} {by} {bz} minecraft:stone',
            f'tp {bot_name} {start_x:.1f} {start_y:.1f} {start_z:.1f} 0 0',
        )
        wait_for_server_line(
            cond,
            captured,
            is_eof,
            mark,
            lambda ln: f'Teleported {bot_name} to' in ln,
            timeout_sec=20.0,
            description='teleport before wrongmove',
        )
        send_probe_cmd(
            f'STEP_MOVE label=wrongmove afterTpCount={tp1} '
            f'startX={start_x:.1f} startY={start_y:.1f} startZ={start_z:.1f} '
            f'targetX={wrong_target_x:.1f} targetY={start_y:.1f} targetZ={start_z:.1f}'
        )
        wrong_kv = read_probe_event('PROBE_MOVE_DONE')

        mark = send_server_cmds(f'data get entity {bot_name} Pos')
        _, wrong_pos_line = wait_for_server_line(
            cond,
            captured,
            is_eof,
            mark,
            lambda ln: ENTITY_POS_RE.search(ln) is not None,
            timeout_sec=15.0,
            description='entity Pos after wrongmove',
        )
        m_wrong = ENTITY_POS_RE.search(wrong_pos_line)
        assert m_wrong is not None
        wrong_server_pos = (float(m_wrong.group(1)), float(m_wrong.group(2)), float(m_wrong.group(3)))

        send_probe_cmd('QUIT')
        read_probe_event('PROBE_BYE')
        if probe_proc.stdin is not None:
            probe_proc.stdin.close()
        rc = probe_proc.wait(timeout=20)
        err_thread.join(timeout=5)
        if rc != 0:
            raise RuntimeError(f'Probe client exited with {rc}:\n{"".join(diag_lines)}')
    finally:
        if probe_proc.poll() is None:
            probe_proc.kill()
            probe_proc.wait(timeout=10)
        err_thread.join(timeout=5)

    return {
        'bot_name': bot_name,
        'brand': brand_value,
        'ingame_version_lines': ingame_ver_lines,
        'start_pos': (start_x, start_y, start_z),
        'obstacle_block': (bx - 1, by, bz),
        'jump60': {
            'target_x': jump_target_x,
            'setbacks': int(jump_kv['setbacks']),
            'client_pos': (float(jump_kv['clientX']), float(jump_kv['clientY']), float(jump_kv['clientZ'])),
            'server_pos': jump_server_pos,
            'server_pos_raw': jump_pos_line.strip(),
        },
        'wrongmove': {
            'target_x': wrong_target_x,
            'setbacks': int(wrong_kv['setbacks']),
            'client_pos': (float(wrong_kv['clientX']), float(wrong_kv['clientY']), float(wrong_kv['clientZ'])),
            'server_pos': wrong_server_pos,
            'server_pos_raw': wrong_pos_line.strip(),
        },
        'diag_log': ''.join(diag_lines),
    }


def extract_spigot_movement_settings(spigot_yml_text: str) -> dict[str, str]:
    found: dict[str, str] = {}
    section = ''
    for raw_ln in spigot_yml_text.splitlines():
        if not raw_ln.strip() or raw_ln.lstrip().startswith('#'):
            continue
        indent = len(raw_ln) - len(raw_ln.lstrip(' '))
        stripped = raw_ln.strip()
        if indent == 0 and stripped.endswith(':'):
            section = stripped[:-1]
        elif indent == 2 and ':' in stripped and section in ('settings', 'ulyxspigot-migrations'):
            k, v = stripped.split(':', 1)
            key_name = k.strip()
            if key_name in ('moved-wrongly-threshold', 'moved-too-quickly-multiplier'):
                found[f'{section}.{key_name}'] = v.strip()
    return found


def run_s20_negative_control(
    abs_jar: Path,
    hook_cmd: list[str],
    classes_dir: Path,
    plugin_jar: Path,
) -> dict[str, object]:
    """Boot an isolated negative-control server with 0.0625 / 10.0 + migration markers true + FailMoveProbe."""
    port = pick_free_port()
    print(f'[Scenario D Negative Control] Booting negative control server on 127.0.0.1:{port}...', flush=True)

    pre_spigot_yml = '\n'.join([
        'config-version: 12',
        'settings:',
        '  moved-wrongly-threshold: 0.0625',
        '  moved-too-quickly-multiplier: 10.0',
        'ulyxspigot-migrations:',
        '  moved-wrongly-threshold: true',
        '  moved-too-quickly-multiplier: true',
        '',
    ])

    with tempfile.TemporaryDirectory(prefix='ulyx-ev-D-negctrl-') as tmp:
        tmp_path = Path(tmp)
        (tmp_path / 'eula.txt').write_text('eula=true\n', encoding='utf-8')
        (tmp_path / 'spigot.yml').write_text(pre_spigot_yml, encoding='utf-8')
        (tmp_path / 'server.properties').write_text(
            '\n'.join([
                'online-mode=false',
                r'level-type=minecraft\:flat',
                'spawn-protection=0',
                f'server-port={port}',
                f'query.port={port}',
                '',
            ]),
            encoding='utf-8',
        )
        plugins_dir = tmp_path / 'plugins'
        plugins_dir.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(plugin_jar, plugins_dir / 'FailMoveProbe.jar')

        proc = subprocess.Popen(
            base_java_cmd(abs_jar, '--nogui'),
            cwd=tmp_path,
            stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            text=True,
            encoding='utf-8',
            errors='replace',
            bufsize=1,
            env=child_env(),
        )

        cond = threading.Condition()
        captured: list[tuple[float, str]] = []
        done_seen = False
        eof_seen = False

        def reader() -> None:
            nonlocal done_seen, eof_seen
            assert proc.stdout is not None
            for line in proc.stdout:
                now = time.monotonic()
                with cond:
                    captured.append((now, line))
                    if DONE_RE.search(line) or 'Done (' in line:
                        done_seen = True
                    cond.notify_all()
            with cond:
                eof_seen = True
                cond.notify_all()

        reader_thread = threading.Thread(target=reader, name='negctrl-stdout', daemon=True)
        reader_thread.start()

        try:
            boot_deadline = time.monotonic() + 240.0
            with cond:
                while not done_seen and not eof_seen:
                    remaining = boot_deadline - time.monotonic()
                    if remaining <= 0:
                        break
                    cond.wait(timeout=min(1.0, remaining))
            if not done_seen:
                tail = ''.join(ln for _, ln in captured[-80:])
                raise RuntimeError(f'Negative control server failed to reach Done:\n{tail}')

            with cond:
                boot_text = ''.join(ln for _, ln in captured)
                login_idx = len(captured)
            if 'FAIL_MOVE_PROBE_READY' not in boot_text:
                raise RuntimeError('FailMoveProbe plugin did not report FAIL_MOVE_PROBE_READY on startup')

            assert proc.stdin is not None
            neg_probe = execute_interactive_probe_session(
                hook_cmd=hook_cmd,
                port=port,
                out_dir=tmp_path / 'probe-out',
                server_dir=tmp_path,
                classes_dir=classes_dir,
                server_stdin=proc.stdin,
                cond=cond,
                captured=captured,
                is_eof=lambda: eof_seen,
                login_search_idx=login_idx,
                collect_brand_and_version=False,
            )

            proc.stdin.write('stop\n')
            proc.stdin.flush()
            proc.stdin.close()
            proc.wait(timeout=120)
        finally:
            if proc.poll() is None:
                proc.kill()
                proc.wait(timeout=15)
            reader_thread.join(timeout=10)

        post_spigot_text = (tmp_path / 'spigot.yml').read_text(encoding='utf-8', errors='replace')
        neg_latest_text = (tmp_path / 'logs' / 'latest.log').read_text(encoding='utf-8', errors='replace')

    return {
        'port': port,
        'post_spigot_settings': extract_spigot_movement_settings(post_spigot_text),
        'probe': neg_probe,
        'latest_log': neg_latest_text,
    }


def verify_and_write_movement_report(
    out_dir: Path,
    d_spigot_text: str,
    d_latest_text: str,
    pos_probe: dict[str, object],
    neg_ctrl: dict[str, object],
) -> None:
    """Assert S20 positive + negative control invariants and write evidence/D-movement.txt."""
    d_settings = extract_spigot_movement_settings(d_spigot_text)
    if d_settings.get('settings.moved-wrongly-threshold') != DOUBLE_MAX_STR:
        raise AssertionError(f'D-spigot.yml moved-wrongly-threshold != {DOUBLE_MAX_STR}: {d_settings}')
    if d_settings.get('settings.moved-too-quickly-multiplier') != DOUBLE_MAX_STR:
        raise AssertionError(f'D-spigot.yml moved-too-quickly-multiplier != {DOUBLE_MAX_STR}: {d_settings}')
    if d_settings.get('ulyxspigot-migrations.moved-wrongly-threshold') != 'true':
        raise AssertionError(f'D-spigot.yml missing migration marker moved-wrongly-threshold=true: {d_settings}')
    if d_settings.get('ulyxspigot-migrations.moved-too-quickly-multiplier') != 'true':
        raise AssertionError(f'D-spigot.yml missing migration marker moved-too-quickly-multiplier=true: {d_settings}')

    pos_too_quickly_lines = [ln for ln in d_latest_text.splitlines() if 'moved too quickly!' in ln]
    pos_wrongly_lines = [ln for ln in d_latest_text.splitlines() if 'moved wrongly!' in ln]
    if pos_too_quickly_lines or pos_wrongly_lines:
        raise AssertionError(
            f'Scenario D latest.log unexpectedly contained movement warnings: '
            f'too_quickly={pos_too_quickly_lines}, wrongly={pos_wrongly_lines}'
        )

    pos_jump = pos_probe['jump60']  # type: ignore[index]
    pos_wrong = pos_probe['wrongmove']  # type: ignore[index]
    if pos_jump['setbacks'] != 0 or abs(pos_jump['server_pos'][0] - pos_jump['target_x']) > 0.05:  # type: ignore[index]
        raise AssertionError(f'Scenario D 60-block jump was not accepted by server: {pos_jump}')
    if pos_wrong['setbacks'] != 0 or abs(pos_wrong['server_pos'][0] - pos_wrong['target_x']) > 0.05:  # type: ignore[index]
        raise AssertionError(f'Scenario D lateral across-block move was not accepted by server: {pos_wrong}')

    neg_settings = neg_ctrl['post_spigot_settings']  # type: ignore[index]
    if float(neg_settings.get('settings.moved-wrongly-threshold', '-1')) != 0.0625:  # type: ignore[union-attr]
        raise AssertionError(f'Negative control spigot.yml did not preserve 0.0625: {neg_settings}')
    if float(neg_settings.get('settings.moved-too-quickly-multiplier', '-1')) != 10.0:  # type: ignore[union-attr]
        raise AssertionError(f'Negative control spigot.yml did not preserve 10.0: {neg_settings}')

    neg_probe = neg_ctrl['probe']  # type: ignore[index]
    neg_start_x = neg_probe['start_pos'][0]  # type: ignore[index]
    neg_jump = neg_probe['jump60']  # type: ignore[index]
    neg_wrong = neg_probe['wrongmove']  # type: ignore[index]
    neg_log = str(neg_ctrl['latest_log'])

    neg_too_quickly_lines = [ln for ln in neg_log.splitlines() if 'moved too quickly!' in ln]
    neg_wrongly_lines = [ln for ln in neg_log.splitlines() if 'moved wrongly!' in ln]
    neg_event_lines = [ln for ln in neg_log.splitlines() if 'FAIL_MOVE_EVENT_FIRED:' in ln]

    if neg_jump['setbacks'] < 1 or abs(neg_jump['server_pos'][0] - neg_start_x) > 0.05:  # type: ignore[index]
        raise AssertionError(f'Negative control 60-block jump was not pulled back to start_x={neg_start_x}: {neg_jump}')
    if neg_wrong['setbacks'] < 1 or abs(neg_wrong['server_pos'][0] - neg_start_x) > 0.05:  # type: ignore[index]
        raise AssertionError(f'Negative control across-block move was not pulled back to start_x={neg_start_x}: {neg_wrong}')
    if not neg_too_quickly_lines:
        raise AssertionError('Negative control latest.log missing "moved too quickly!" warning')
    if not neg_wrongly_lines:
        raise AssertionError('Negative control latest.log missing "moved wrongly!" warning')
    if not any('reason=MOVED_TOO_QUICKLY' in ln for ln in neg_event_lines):
        raise AssertionError(f'Negative control missing PlayerFailMoveEvent MOVED_TOO_QUICKLY: {neg_event_lines}')
    if not any('reason=MOVED_WRONGLY' in ln for ln in neg_event_lines):
        raise AssertionError(f'Negative control missing PlayerFailMoveEvent MOVED_WRONGLY: {neg_event_lines}')

    pos_start = pos_probe['start_pos']  # type: ignore[index]
    pos_obs = pos_probe['obstacle_block']  # type: ignore[index]
    neg_start = neg_probe['start_pos']  # type: ignore[index]
    neg_obs = neg_probe['obstacle_block']  # type: ignore[index]

    report_lines = [
        '=== S20 Runtime Movement Defaults Verification & Negative Control ===',
        '',
        '[1] Scenario D Freshly Generated D-spigot.yml',
        f'  settings.moved-wrongly-threshold: {d_settings["settings.moved-wrongly-threshold"]}',
        f'  settings.moved-too-quickly-multiplier: {d_settings["settings.moved-too-quickly-multiplier"]}',
        f'  ulyxspigot-migrations.moved-wrongly-threshold: {d_settings["ulyxspigot-migrations.moved-wrongly-threshold"]}',
        f'  ulyxspigot-migrations.moved-too-quickly-multiplier: {d_settings["ulyxspigot-migrations.moved-too-quickly-multiplier"]}',
        '',
        '[2] Scenario D Positive Runtime Test (Default Double.MAX_VALUE, Survival, Non-OP, No Flight)',
        f'  Bot: {pos_probe["bot_name"]}',
        f'  Start position: ({pos_start[0]:.3f}, {pos_start[1]:.3f}, {pos_start[2]:.3f})',
        f'  Step A (60-block horizontal jump in 1 packet -> target X={pos_jump["target_x"]:.3f}):',
        f'    Client setback teleports received: {pos_jump["setbacks"]}',
        f'    Server authoritative entity Pos: {pos_jump["server_pos_raw"]}',
        f'    Result: ACCEPTED ({pos_jump["server_pos"][0]:.3f}, {pos_jump["server_pos"][1]:.3f}, {pos_jump["server_pos"][2]:.3f})',
        f'  Step B (Lateral -2.0 move across ground stone block at {pos_obs} -> target X={pos_wrong["target_x"]:.3f}):',
        f'    Client setback teleports received: {pos_wrong["setbacks"]}',
        f'    Server authoritative entity Pos: {pos_wrong["server_pos_raw"]}',
        f'    Result: ACCEPTED ({pos_wrong["server_pos"][0]:.3f}, {pos_wrong["server_pos"][1]:.3f}, {pos_wrong["server_pos"][2]:.3f})',
        f'  D-latest.log "moved too quickly!" count: {len(pos_too_quickly_lines)}',
        f'  D-latest.log "moved wrongly!" count: {len(pos_wrongly_lines)}',
        '',
        '[3] Negative Control Runtime Test (Admin-Reverted 0.0625 / 10.0 + Migration Markers true + FailMoveProbe)',
        f'  Isolated negative-control TCP port: {neg_ctrl["port"]}',
        f'  Post-boot spigot.yml settings.moved-wrongly-threshold: {neg_settings["settings.moved-wrongly-threshold"]} (preserved)',
        f'  Post-boot spigot.yml settings.moved-too-quickly-multiplier: {neg_settings["settings.moved-too-quickly-multiplier"]} (preserved)',
        f'  Post-boot spigot.yml ulyxspigot-migrations.moved-wrongly-threshold: {neg_settings["ulyxspigot-migrations.moved-wrongly-threshold"]}',
        f'  Post-boot spigot.yml ulyxspigot-migrations.moved-too-quickly-multiplier: {neg_settings["ulyxspigot-migrations.moved-too-quickly-multiplier"]}',
        f'  Start position: ({neg_start[0]:.3f}, {neg_start[1]:.3f}, {neg_start[2]:.3f})',
        f'  Step A (60-block horizontal jump in 1 packet -> target X={neg_jump["target_x"]:.3f}):',
        f'    Client setback teleports received: {neg_jump["setbacks"]}',
        f'    Server authoritative entity Pos after setback: {neg_jump["server_pos_raw"]}',
        f'    Result: REJECTED & PULLED BACK to ({neg_jump["server_pos"][0]:.3f}, {neg_jump["server_pos"][1]:.3f}, {neg_jump["server_pos"][2]:.3f})',
        f'  Step B (Lateral -2.0 move across ground stone block at {neg_obs} -> target X={neg_wrong["target_x"]:.3f}):',
        f'    Client setback teleports received: {neg_wrong["setbacks"]}',
        f'    Server authoritative entity Pos after setback: {neg_wrong["server_pos_raw"]}',
        f'    Result: REJECTED & PULLED BACK to ({neg_wrong["server_pos"][0]:.3f}, {neg_wrong["server_pos"][1]:.3f}, {neg_wrong["server_pos"][2]:.3f})',
        f'  Negative control latest.log "moved too quickly!" count: {len(neg_too_quickly_lines)}',
        f'  Negative control latest.log "moved wrongly!" count: {len(neg_wrongly_lines)}',
        '  Verbatim negative control latest.log movement warnings & PlayerFailMoveEvent lines:',
    ]
    for ln in [*neg_too_quickly_lines, *neg_wrongly_lines, *neg_event_lines]:
        report_lines.append(f'    {ln}')
    report_lines.extend([
        '',
        'OVERALL S20 RUNTIME & NEGATIVE CONTROL VERDICT: PASS',
        '',
    ])
    (out_dir / 'D-movement.txt').write_text('\n'.join(report_lines), encoding='utf-8')


def run_scenario_d(abs_jar: Path, out_dir: Path, run_probe: bool) -> dict[str, object]:
    print('[Scenario D] Preparing full startup, version command, status ping, and clean stop...', flush=True)
    hook = resolve_brand_probe_hook() if run_probe else None
    prepare_brand_probe_deps(hook)

    port = pick_free_port()
    probe_status = 'disabled (--no-probe)' if not run_probe else ('not present' if hook is None else 'pending')
    status_json_parsed: dict[str, object] = {}

    with (
        tempfile.TemporaryDirectory(prefix='ulyx-ev-D-') as tmp,
        tempfile.TemporaryDirectory(prefix='ulyx-ev-probe-build-') as probe_build_tmp,
    ):
        tmp_path = Path(tmp)
        probe_build_dir = Path(probe_build_tmp)
        probe_classes_dir = probe_build_dir / 'client-classes'
        (tmp_path / 'eula.txt').write_text('eula=true\n', encoding='utf-8')
        (tmp_path / 'server.properties').write_text(
            '\n'.join([
                'online-mode=false',
                r'level-type=minecraft\:flat',
                'spawn-protection=0',
                f'server-port={port}',
                f'query.port={port}',
                '',
            ]),
            encoding='utf-8',
        )

        proc = subprocess.Popen(
            base_java_cmd(abs_jar, '--nogui'),
            cwd=tmp_path,
            stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            text=True,
            encoding='utf-8',
            errors='replace',
            bufsize=1,
            env=child_env(),
        )

        cond = threading.Condition()
        captured: list[tuple[float, str]] = []
        done_seen = False
        eof_seen = False

        def reader() -> None:
            nonlocal done_seen, eof_seen
            assert proc.stdout is not None
            for line in proc.stdout:
                now = time.monotonic()
                with cond:
                    captured.append((now, line))
                    if DONE_RE.search(line) or 'Done (' in line:
                        done_seen = True
                    cond.notify_all()
            with cond:
                eof_seen = True
                cond.notify_all()

        reader_thread = threading.Thread(target=reader, name='scenario-d-stdout', daemon=True)
        reader_thread.start()

        def wait_for_quiet(quiet_sec: float, max_wait_sec: float, min_wait_sec: float = 0.0) -> None:
            start = time.monotonic()
            deadline = start + max_wait_sec
            with cond:
                while True:
                    now = time.monotonic()
                    if eof_seen or now >= deadline:
                        return
                    last_ts = captured[-1][0] if captured else start
                    elapsed = now - start
                    quiet_for = now - last_ts
                    if elapsed >= min_wait_sec and quiet_for >= quiet_sec:
                        return
                    remaining = min(deadline - now, max(0.05, quiet_sec - quiet_for, min_wait_sec - elapsed))
                    cond.wait(timeout=remaining)

        try:
            boot_deadline = time.monotonic() + 240.0
            with cond:
                while not done_seen and not eof_seen:
                    remaining = boot_deadline - time.monotonic()
                    if remaining <= 0:
                        break
                    cond.wait(timeout=min(1.0, remaining))

            if not done_seen:
                tail = ''.join(ln for _, ln in captured[-80:])
                raise RuntimeError(
                    f'Scenario D failed to reach Done (exit={proc.poll()}):\n{tail}'
                )

            # Let any immediate post-Done startup log lines settle before issuing `version`.
            wait_for_quiet(quiet_sec=1.5, max_wait_sec=6.0, min_wait_sec=1.0)

            with cond:
                ver_start_idx = len(captured)

            assert proc.stdin is not None
            proc.stdin.write('version\n')
            proc.stdin.flush()

            # Wait for PaperVersionFetcher async output to finish completely.
            wait_for_quiet(quiet_sec=2.0, max_wait_sec=12.0, min_wait_sec=4.0)

            with cond:
                ver_end_idx = len(captured)
                ver_lines = [ln for _, ln in captured[ver_start_idx:ver_end_idx]]

            (out_dir / 'D-version-cmd.txt').write_text(''.join(ver_lines), encoding='utf-8')
            if not ver_lines:
                raise RuntimeError('Scenario D `version` command produced no console output')

            print(f'[Scenario D] Querying Minecraft Status Ping on 127.0.0.1:{port}...', flush=True)
            raw_status_json = query_status_ping('127.0.0.1', port)
            (out_dir / 'D-status-ping.json').write_text(raw_status_json + '\n', encoding='utf-8')
            status_json_parsed = json.loads(raw_status_json)

            pos_probe_result: dict[str, object] | None = None
            if hook is not None:
                _, hook_cmd, _ = hook
                with cond:
                    login_search_idx = len(captured)
                print(f'[Scenario D] Running interactive brand_probe session via {hook_cmd[1]}...', flush=True)
                pos_probe_result = execute_interactive_probe_session(
                    hook_cmd=hook_cmd,
                    port=port,
                    out_dir=out_dir,
                    server_dir=tmp_path,
                    classes_dir=probe_classes_dir,
                    server_stdin=proc.stdin,
                    cond=cond,
                    captured=captured,
                    is_eof=lambda: eof_seen,
                    login_search_idx=login_search_idx,
                    collect_brand_and_version=True,
                )
                probe_status = f'executed ({Path(hook_cmd[1]).name} + S20 negative control)'

            proc.stdin.write('stop\n')
            proc.stdin.flush()
            proc.stdin.close()
            proc.wait(timeout=120)
        finally:
            if proc.poll() is None:
                proc.kill()
                proc.wait(timeout=15)
            reader_thread.join(timeout=10)

        console_text = ''.join(ln for _, ln in captured)
        (out_dir / 'D-console.log').write_text(console_text, encoding='utf-8')

        copy_map = [
            (tmp_path / 'logs' / 'latest.log', out_dir / 'D-latest.log'),
            (tmp_path / 'spigot.yml', out_dir / 'D-spigot.yml'),
            (tmp_path / 'purpur.yml', out_dir / 'D-purpur.yml'),
            (tmp_path / 'config' / 'paper-global.yml', out_dir / 'D-paper-global.yml'),
            (tmp_path / 'config' / 'paper-world-defaults.yml', out_dir / 'D-paper-world-defaults.yml'),
            (tmp_path / 'ulyxspigot' / 'ulyxspigot.yml', out_dir / 'D-ulyxspigot.yml'),
        ]
        for src_path, dst_path in copy_map:
            if src_path.is_file():
                shutil.copyfile(src_path, dst_path)

        d_purpur_path = out_dir / 'D-purpur.yml'
        if not d_purpur_path.is_file() or d_purpur_path.stat().st_size == 0:
            raise AssertionError(f'Scenario D missing or empty D-purpur.yml: {d_purpur_path}')
        d_purpur_text = d_purpur_path.read_text(encoding='utf-8', errors='replace')
        if 'server-mod-name: UlyxSpigot' not in d_purpur_text:
            raise AssertionError("Scenario D D-purpur.yml missing 'server-mod-name: UlyxSpigot'")

        d_brand_val = ''
        d_ingame_ver_lines: list[str] = []
        if hook is not None and pos_probe_result is not None:
            _, hook_cmd, probe_dir = hook
            if str(probe_dir) not in sys.path:
                sys.path.insert(0, str(probe_dir))
            import run_probe as probe_mod  # type: ignore[import-not-found]

            fail_move_jar = probe_build_dir / 'FailMoveProbe.jar'
            probe_mod.build_fail_move_plugin_jar(fail_move_jar, server_dir=tmp_path, mc=TARGET_MC)
            neg_ctrl_result = run_s20_negative_control(
                abs_jar=abs_jar,
                hook_cmd=hook_cmd,
                classes_dir=probe_classes_dir,
                plugin_jar=fail_move_jar,
            )
            probe_log_sections = [
                '=== Scenario D Probe Session Diagnostics ===',
                str(pos_probe_result['diag_log']).rstrip(),
                '',
                '=== Negative Control Probe Session Diagnostics ===',
                str(neg_ctrl_result['probe']['diag_log']).rstrip(),  # type: ignore[index]
                '',
            ]
            (out_dir / 'D-brand-probe.log').write_text('\n'.join(probe_log_sections), encoding='utf-8')

            d_spigot_text = (out_dir / 'D-spigot.yml').read_text(encoding='utf-8', errors='replace')
            d_latest_text = (out_dir / 'D-latest.log').read_text(encoding='utf-8', errors='replace')
            verify_and_write_movement_report(
                out_dir=out_dir,
                d_spigot_text=d_spigot_text,
                d_latest_text=d_latest_text,
                pos_probe=pos_probe_result,
                neg_ctrl=neg_ctrl_result,
            )

            d_brand_val = (out_dir / 'D-brand.txt').read_text(encoding='utf-8').strip()
            d_ingame_ver_lines = [
                ln for ln in (out_dir / 'D-ingame-version.txt').read_text(encoding='utf-8').splitlines() if ln.strip()
            ]
            if d_brand_val != 'UlyxSpigot':
                raise AssertionError(f"Expected D-brand.txt to equal 'UlyxSpigot', got {d_brand_val!r}")
            if not any(EXPECTED_VERSION in ln for ln in d_ingame_ver_lines):
                raise AssertionError(
                    f'Expected D-ingame-version.txt to mention version {EXPECTED_VERSION!r}: {d_ingame_ver_lines}'
                )

    return {
        'port': port,
        'probe_status': probe_status,
        'status_ping': status_json_parsed,
        'brand': d_brand_val,
        'ingame_version': d_ingame_ver_lines,
        'movement_verified': hook is not None,
        'purpur_server_mod_name': 'UlyxSpigot',
    }


def run_scenario_e(abs_jar: Path, out_dir: Path) -> int:
    print('[Scenario E] Running bind-failure startup check...', flush=True)
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as blocker:
        blocker.bind(('127.0.0.1', 0))
        blocker.listen(1)
        occupied_port = int(blocker.getsockname()[1])

        with tempfile.TemporaryDirectory(prefix='ulyx-ev-E-') as tmp:
            tmp_path = Path(tmp)
            (tmp_path / 'eula.txt').write_text('eula=true\n', encoding='utf-8')
            (tmp_path / 'server.properties').write_text(
                '\n'.join([
                    'server-ip=127.0.0.1',
                    f'server-port={occupied_port}',
                    'online-mode=false',
                    r'level-type=minecraft\:flat',
                    '',
                ]),
                encoding='utf-8',
            )
            res = subprocess.run(
                base_java_cmd(abs_jar, '--nogui'),
                cwd=tmp_path,
                stdin=subprocess.DEVNULL,
                stdout=subprocess.PIPE,
                stderr=subprocess.STDOUT,
                text=True,
                encoding='utf-8',
                errors='replace',
                env=child_env(),
                timeout=180,
            )

    (out_dir / 'E-bind-fail.log').write_text(res.stdout, encoding='utf-8')
    if 'FAILED TO BIND TO PORT' not in res.stdout:
        raise RuntimeError(
            f'Scenario E did not produce FAILED TO BIND TO PORT (exit={res.returncode}):\n{res.stdout}'
        )
    return occupied_port


def split_log_prefix(raw_line: str) -> tuple[str, str]:
    """Separate `[HH:MM:SS INFO]: [Logger]` or `[HH:MM:SS] [Thread/INFO]: [Logger]` from message text."""
    m_latest = LATEST_LOG_PREFIX_RE.match(raw_line)
    if m_latest:
        ts, thread_level, logger_name, msg = m_latest.groups()
        prefix = f'[{ts}] [{thread_level}]'
        if logger_name:
            prefix += f' [{logger_name}]'
        return prefix, msg

    m_console = CONSOLE_LOG_PREFIX_RE.match(raw_line)
    if m_console:
        ts_level, logger_name, msg = m_console.groups()
        prefix = f'[{ts_level}]'
        if logger_name:
            prefix += f' [{logger_name}]'
        return prefix, msg

    return '', raw_line


def sanitize_tsv_cell(text: str) -> str:
    return text.replace('\t', '    ').replace('\r', '').replace('\n', '')


def resolve_asm_classpath(abs_jar: Path, scratch_dir: Path) -> str:
    """Locate ASM JARs from smoke/<mc>/libraries (after build.py) or extract from outer JAR."""
    smoke_libs = REPO_ROOT / 'smoke' / TARGET_MC / 'libraries'
    if smoke_libs.is_dir():
        asm_jars = sorted(str(p) for p in smoke_libs.rglob('asm*.jar'))
        if asm_jars:
            return os.pathsep.join(asm_jars)

    extracted_dir = scratch_dir / 'asm-libs'
    extracted_dir.mkdir(parents=True, exist_ok=True)
    extracted: list[str] = []
    with zipfile.ZipFile(abs_jar) as zf:
        for idx, name in enumerate(sorted(zf.namelist())):
            if name.startswith('META-INF/libraries/org/ow2/asm/') and name.endswith('.jar'):
                dst = extracted_dir / f'{idx}-{Path(name).name}'
                dst.write_bytes(zf.read(name))
                extracted.append(str(dst))
    if not extracted:
        raise RuntimeError(f'Could not locate org.objectweb.asm JARs in {smoke_libs} or inside {abs_jar}')
    return os.pathsep.join(extracted)


def run_brand_scan(abs_jar: Path, out_dir: Path) -> dict[str, object]:
    """Compile and execute tools-sv/BrandScan.java against abs_jar, writing out_dir/brand-scan.tsv."""
    brand_scan_src = REPO_ROOT / 'tools-sv' / 'BrandScan.java'
    if not brand_scan_src.is_file():
        raise FileNotFoundError(f'BrandScan.java not found: {brand_scan_src}')

    brand_scan_tsv = out_dir / 'brand-scan.tsv'
    print('[BrandScan] Compiling and running static ASM brand scan...', flush=True)
    with tempfile.TemporaryDirectory(prefix='ulyx-ev-brandscan-') as tmp:
        tmp_path = Path(tmp)
        classes_dir = tmp_path / 'classes'
        classes_dir.mkdir(parents=True, exist_ok=True)
        asm_cp = resolve_asm_classpath(abs_jar, tmp_path)

        compile_res = subprocess.run(
            [
                'javac',
                '-proc:none',
                '-encoding',
                'UTF-8',
                '-cp',
                asm_cp,
                '-d',
                str(classes_dir),
                str(brand_scan_src),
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
        if compile_res.returncode != 0:
            raise RuntimeError(
                f'Failed to compile BrandScan.java (exit={compile_res.returncode}):\n{compile_res.stdout}'
            )

        run_cp = os.pathsep.join([str(classes_dir), asm_cp])
        scan_res = subprocess.run(
            [
                'java',
                '-Xmx384m',
                '-cp',
                run_cp,
                'BrandScan',
                str(abs_jar),
                str(brand_scan_tsv),
            ],
            cwd=REPO_ROOT,
            stdin=subprocess.DEVNULL,
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            text=True,
            encoding='utf-8',
            errors='replace',
            env=child_env(),
            timeout=180,
        )
        if scan_res.stdout.strip():
            print(scan_res.stdout.rstrip(), flush=True)
        if scan_res.returncode != 0:
            raise RuntimeError(
                f'BrandScan execution failed (exit={scan_res.returncode}):\n{scan_res.stdout}'
            )

    if not brand_scan_tsv.is_file():
        raise RuntimeError(f'BrandScan did not create {brand_scan_tsv}')

    manifest_lines: list[str] = []
    scan_count_lines: list[str] = []
    for ln in scan_res.stdout.splitlines():
        s = ln.strip()
        if ' MANIFEST:' in s or ' MANIFEST.MF:' in s:
            manifest_lines.append(s.removeprefix('[BrandScan] ').strip())
        elif s.startswith('[BrandScan] Scanned '):
            scan_count_lines.append(s.removeprefix('[BrandScan] ').strip())

    raw_lines = brand_scan_tsv.read_text(encoding='utf-8').splitlines()
    if not raw_lines:
        raise RuntimeError('brand-scan.tsv is empty (missing header)')
    header = raw_lines[0].split('\t')
    expected_cols = [
        'container',
        'archive_entry',
        'target',
        'member',
        'source_kind',
        'line_no',
        'exact_word_Paper',
        'in_brandoutput_list',
        'category',
        'sink_hint',
        'literal',
    ]
    if header != expected_cols:
        raise RuntimeError(f'Unexpected brand-scan.tsv header: {header!r}')

    containers = ('outer-paperclip', 'inner-server', 'inner-api')
    categories = (
        'Paperclip bootstrap',
        'Manifest',
        'Command',
        'CrashReport',
        'Logger-Exception',
        'Compatibility-Config-Key',
    )
    by_container: dict[str, dict[str, int]] = {
        c: {'total': 0, 'exact': 0, 'in_brandoutput': 0, 'in_brandoutput_exact': 0}
        for c in containers
    }
    by_category: dict[str, dict[str, int]] = {
        cat: {'total': 0, 'exact': 0, 'in_brandoutput': 0, 'in_brandoutput_exact': 0}
        for cat in categories
    }

    total_rows = 0
    exact_rows = 0
    in_bo_rows = 0
    in_bo_exact_rows = 0

    for idx, line in enumerate(raw_lines[1:], start=2):
        parts = line.split('\t')
        if len(parts) != 11:
            raise RuntimeError(f'Malformed row at brand-scan.tsv:{idx}: got {len(parts)} columns')
        container, _, _, _, _, _, exact_s, in_bo_s, category, _, _ = parts
        is_exact = (exact_s == 'true')
        is_in_bo = (in_bo_s == 'true')

        total_rows += 1
        if is_exact:
            exact_rows += 1
        if is_in_bo:
            in_bo_rows += 1
            if is_exact:
                in_bo_exact_rows += 1

        c_bucket = by_container.setdefault(
            container, {'total': 0, 'exact': 0, 'in_brandoutput': 0, 'in_brandoutput_exact': 0}
        )
        c_bucket['total'] += 1
        if is_exact:
            c_bucket['exact'] += 1
        if is_in_bo:
            c_bucket['in_brandoutput'] += 1
            if is_exact:
                c_bucket['in_brandoutput_exact'] += 1

        cat_bucket = by_category.setdefault(
            category, {'total': 0, 'exact': 0, 'in_brandoutput': 0, 'in_brandoutput_exact': 0}
        )
        cat_bucket['total'] += 1
        if is_exact:
            cat_bucket['exact'] += 1
        if is_in_bo:
            cat_bucket['in_brandoutput'] += 1
            if is_exact:
                cat_bucket['in_brandoutput_exact'] += 1

    return {
        'tsv_bytes': brand_scan_tsv.stat().st_size,
        'tsv_lines': len(raw_lines),
        'total_rows': total_rows,
        'exact_rows': exact_rows,
        'in_brandoutput_rows': in_bo_rows,
        'in_brandoutput_exact_rows': in_bo_exact_rows,
        'outside_brandoutput_exact_rows': exact_rows - in_bo_exact_rows,
        'by_container': by_container,
        'by_category': by_category,
        'manifest_lines': manifest_lines,
        'scan_count_lines': scan_count_lines,
    }


def matches_scan_glob(filename: str) -> bool:
    if filename in ('paper-hits.tsv', 'brand-scan.tsv', 'SUMMARY.md', *PROBE_DIAGNOSTIC_FILES):
        return False
    return any(fnmatch.fnmatchcase(filename, pat) for pat in SCAN_PATTERNS)


def scan_paper_hits(out_dir: Path) -> tuple[list[dict[str, object]], dict[str, dict[str, int]]]:
    rows: list[dict[str, object]] = []
    per_file_stats: dict[str, dict[str, int]] = {}

    for file_path in sorted(p for p in out_dir.iterdir() if p.is_file()):
        name = file_path.name
        if name in ('paper-hits.tsv', 'brand-scan.tsv', 'SUMMARY.md'):
            continue
        lines = file_path.read_text(encoding='utf-8', errors='replace').splitlines()
        scanned = matches_scan_glob(name)
        ci_hits = 0
        word_hits = 0
        msg_word_hits = 0

        if scanned:
            for idx, raw_line in enumerate(lines, start=1):
                if PAPER_CI_RE.search(raw_line):
                    ci_hits += 1
                    has_word = bool(PAPER_WORD_RE.search(raw_line))
                    prefix_part, msg_part = split_log_prefix(raw_line)
                    if has_word:
                        word_hits += 1
                    if PAPER_WORD_RE.search(msg_part):
                        msg_word_hits += 1
                    rows.append({
                        'file': name,
                        'line_no': idx,
                        'has_word_Paper_boundary': 'true' if has_word else 'false',
                        'logger_or_thread_part': prefix_part,
                        'message_part': msg_part,
                        'raw_line': raw_line,
                    })

        per_file_stats[name] = {
            'bytes': file_path.stat().st_size,
            'lines': len(lines),
            'scanned': 1 if scanned else 0,
            'ci_hits': ci_hits,
            'word_hits': word_hits,
            'msg_word_hits': msg_word_hits,
        }

    tsv_lines = [
        '\t'.join([
            'file',
            'line_no',
            'has_word_Paper_boundary',
            'logger_or_thread_part',
            'message_part',
            'raw_line',
        ])
    ]
    for row in rows:
        tsv_lines.append(
            '\t'.join([
                sanitize_tsv_cell(str(row['file'])),
                str(row['line_no']),
                str(row['has_word_Paper_boundary']),
                sanitize_tsv_cell(str(row['logger_or_thread_part'])),
                sanitize_tsv_cell(str(row['message_part'])),
                sanitize_tsv_cell(str(row['raw_line'])),
            ])
        )
    (out_dir / 'paper-hits.tsv').write_text('\n'.join(tsv_lines) + '\n', encoding='utf-8')
    return rows, per_file_stats


def write_summary(
    out_dir: Path,
    commit_sha: str,
    abs_jar: Path,
    jar_sha256: str,
    a_last_line: str,
    boot_enabled: bool,
    d_meta: dict[str, object] | None,
    e_port: int | None,
    rows: list[dict[str, object]],
    per_file_stats: dict[str, dict[str, int]],
    brand_scan_meta: dict[str, object],
) -> None:
    version_ok = (a_last_line == EXPECTED_VERSION)
    total_ci_hits = sum(v['ci_hits'] for v in per_file_stats.values() if v['scanned'])
    total_word_hits = sum(v['word_hits'] for v in per_file_stats.values() if v['scanned'])
    total_msg_word_hits = sum(v['msg_word_hits'] for v in per_file_stats.values() if v['scanned'])

    md: list[str] = [
        '# UlyxSpigot Bootstrap Evidence Summary',
        '',
        f'- **Commit SHA:** `{commit_sha}`',
        f'- **JAR file:** `{abs_jar.name}` (`{abs_jar.stat().st_size}` bytes)',
        f'- **JAR SHA-256:** `{jar_sha256}`',
        f'- **Expected `VERSION`:** `{EXPECTED_VERSION}`',
        f'- **Last non-empty line of `A-version.txt`:** `{a_last_line}` (`{"PASS" if version_ok else "FAIL"}`)',
        f'- **Boot scenarios (C, D, E):** `{"enabled" if boot_enabled else "skipped (--no-boot)"}`',
    ]

    if d_meta is not None:
        md.append(f'- **Scenario D TCP port:** `{d_meta["port"]}`')
        md.append(f'- **Scenario D `brand_probe` hook:** `{d_meta["probe_status"]}`')
        ping = d_meta.get('status_ping')
        if isinstance(ping, dict):
            ver_info = ping.get('version', {})
            desc_info = ping.get('description', {})
            md.append(
                f'- **Scenario D Status Ping `version`:** `name={json.dumps(ver_info.get("name"))}`, '
                f'`protocol={json.dumps(ver_info.get("protocol"))}`'
            )
            md.append(f'- **Scenario D Status Ping `description`:** `{json.dumps(desc_info, ensure_ascii=False)}`')
        brand_val = d_meta.get('brand')
        if isinstance(brand_val, str) and brand_val:
            md.append(f'- **Scenario D F3 `minecraft:brand` (`D-brand.txt`):** `{brand_val}`')
        ingame_ver = d_meta.get('ingame_version')
        if isinstance(ingame_ver, list) and ingame_ver:
            md.append(f'- **Scenario D in-game `/version` (`D-ingame-version.txt`):** `{len(ingame_ver)}` line(s) captured')
        if d_meta.get('movement_verified'):
            md.append('- **Scenario D S20 movement & negative control (`D-movement.txt`):** `PASS`')
        if d_meta.get('purpur_server_mod_name'):
            md.append(
                f'- **Scenario D Purpur config (`D-purpur.yml`):** '
                f'`server-mod-name: {d_meta["purpur_server_mod_name"]}` (`PASS`)'
            )

    if e_port is not None:
        md.append(f'- **Scenario E occupied port (`127.0.0.1`):** `{e_port}`')

    md.extend([
        f'- **Total scanned `paper` hits (case-insensitive):** `{total_ci_hits}`',
        f'- **Total scanned `\\bPaper\\b` hits (word boundary):** `{total_word_hits}`',
        f'- **Total scanned `\\bPaper\\b` hits inside `message_part`:** `{total_msg_word_hits}`',
        f'- **Static ASM scan (`brand-scan.tsv`) `paper` hits (`re.I`):** `{brand_scan_meta["total_rows"]}` '
        f'(`{brand_scan_meta["tsv_bytes"]}` bytes, `{brand_scan_meta["tsv_lines"]}` lines)',
        f'- **Static ASM scan (`brand-scan.tsv`) `\\bPaper\\b` hits (`exact_word_Paper=true`):** `{brand_scan_meta["exact_rows"]}` '
        f'(`in_brandoutput_list=true`: `{brand_scan_meta["in_brandoutput_exact_rows"]}`, '
        f'`in_brandoutput_list=false`: `{brand_scan_meta["outside_brandoutput_exact_rows"]}`)',
        '',
        '## Evidence Files (A–E)',
        '',
        '| File | Bytes | Lines | Scanned (`paper-hits.tsv`) | `paper` hits (`re.I`) | `\\bPaper\\b` hits | `message_part` `\\bPaper\\b` hits |',
        '| --- | ---: | ---: | :---: | ---: | ---: | ---: |',
    ])

    for name, st in sorted(per_file_stats.items()):
        if st['scanned']:
            scanned_flag = 'yes'
        elif name in PROBE_DIAGNOSTIC_FILES:
            scanned_flag = 'no (S16/S20 probe diagnostics)'
        else:
            scanned_flag = 'no (config snapshot)'
        ci_cell = str(st['ci_hits']) if st['scanned'] else '—'
        word_cell = str(st['word_hits']) if st['scanned'] else '—'
        msg_word_cell = str(st['msg_word_hits']) if st['scanned'] else '—'
        md.append(
            f'| `{name}` | {st["bytes"]} | {st["lines"]} | {scanned_flag} | {ci_cell} | {word_cell} | {msg_word_cell} |'
        )

    md.append('')
    if rows:
        md.extend([
            '## Breakdown of Scanned `paper` Hits',
            '',
            'See `paper-hits.tsv` for full machine-readable rows (`file`, `line_no`, `has_word_Paper_boundary`, `logger_or_thread_part`, `message_part`, `raw_line`).',
            '',
        ])
    else:
        md.extend([
            '## Breakdown of Scanned `paper` Hits',
            '',
            'Zero case-insensitive `paper` hits were found across all scanned A–E output files.',
            '',
        ])

    md.extend([
        '## Static Bytecode & Metadata Brand Scan (`BrandScan.java` -> `brand-scan.tsv`)',
        '',
    ])
    scan_count_lines = brand_scan_meta.get('scan_count_lines', [])
    if isinstance(scan_count_lines, list):
        for sc_line in scan_count_lines:
            md.append(f'- `{sc_line}`')
    manifest_lines = brand_scan_meta.get('manifest_lines', [])
    if isinstance(manifest_lines, list):
        for mf_line in manifest_lines:
            md.append(f'- `{mf_line}`')
    md.extend([
        '',
        '### Breakdown by Container',
        '',
        '| Container | Total `paper` (`re.I`) | `exact_word_Paper` (`\\bPaper\\b`) | `in_brandoutput_list` | `in_brandoutput_list` & `\\bPaper\\b` |',
        '| --- | ---: | ---: | ---: | ---: |',
    ])
    by_container = brand_scan_meta.get('by_container', {})
    if isinstance(by_container, dict):
        for c_name, c_st in by_container.items():
            md.append(
                f'| `{c_name}` | {c_st["total"]} | {c_st["exact"]} | '
                f'{c_st["in_brandoutput"]} | {c_st["in_brandoutput_exact"]} |'
            )
    md.extend([
        '',
        '### Breakdown by Preliminary Category',
        '',
        '| Category | Total `paper` (`re.I`) | `exact_word_Paper` (`\\bPaper\\b`) | `in_brandoutput_list` | `in_brandoutput_list` & `\\bPaper\\b` |',
        '| --- | ---: | ---: | ---: | ---: |',
    ])
    by_category = brand_scan_meta.get('by_category', {})
    if isinstance(by_category, dict):
        for cat_name, cat_st in by_category.items():
            md.append(
                f'| `{cat_name}` | {cat_st["total"]} | {cat_st["exact"]} | '
                f'{cat_st["in_brandoutput"]} | {cat_st["in_brandoutput_exact"]} |'
            )
    md.extend([
        '',
        'See `brand-scan.tsv` for all machine-readable static rows (`container`, `archive_entry`, `target`, `member`, `source_kind`, `line_no`, `exact_word_Paper`, `in_brandoutput_list`, `category`, `sink_hint`, `literal`).',
        '',
    ])

    (out_dir / 'SUMMARY.md').write_text('\n'.join(md), encoding='utf-8')


def _default_mc() -> str:
    root_meta = REPO_ROOT / 'version.json'
    if root_meta.is_file():
        try:
            return str(json.loads(root_meta.read_text(encoding='utf-8'))['mc_version'])
        except Exception:
            pass
    return '1.21.11'


def main() -> None:
    default_mc = _default_mc()
    parser = argparse.ArgumentParser(description='Collect UlyxSpigot bootstrap & runtime branding evidence.')
    parser.add_argument('--mc', default=default_mc, help=f'Minecraft version folder (default: {default_mc})')
    parser.add_argument('--jar', default=None, help='Path to built UlyxSpigot JAR')
    parser.add_argument('--out', default='evidence', help='Directory to write evidence artifacts')
    parser.add_argument('--no-boot', action='store_true', help='Skip server startup scenarios C, D, and E')
    parser.add_argument('--no-probe', action='store_true', help='Skip optional tools-sv/brand_probe hook in Scenario D')
    args = parser.parse_args()

    global TARGET_MC
    TARGET_MC = args.mc
    jar_arg = args.jar if args.jar else f'UlyxSpigot-{args.mc}-{EXPECTED_VERSION}.jar'
    abs_jar = Path(jar_arg).resolve()
    if not abs_jar.is_file():
        raise FileNotFoundError(f'Server JAR not found: {abs_jar}')

    out_dir = Path(args.out).resolve()
    if out_dir.exists():
        shutil.rmtree(out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)

    commit_sha = git_commit_sha()
    jar_sha256 = sha256_file(abs_jar)
    print(f'[init] Commit={commit_sha} JAR={abs_jar} SHA256={jar_sha256}', flush=True)

    brand_scan_meta = run_brand_scan(abs_jar, out_dir)
    a_last_line = run_scenario_a(abs_jar, out_dir)
    run_scenario_b(abs_jar, out_dir)

    d_meta: dict[str, object] | None = None
    e_port: int | None = None
    if not args.no_boot:
        run_scenario_c(abs_jar, out_dir)
        d_meta = run_scenario_d(abs_jar, out_dir, run_probe=not args.no_probe)
        e_port = run_scenario_e(abs_jar, out_dir)

    rows, per_file_stats = scan_paper_hits(out_dir)
    write_summary(
        out_dir=out_dir,
        commit_sha=commit_sha,
        abs_jar=abs_jar,
        jar_sha256=jar_sha256,
        a_last_line=a_last_line,
        boot_enabled=not args.no_boot,
        d_meta=d_meta,
        e_port=e_port,
        rows=rows,
        per_file_stats=per_file_stats,
        brand_scan_meta=brand_scan_meta,
    )

    if a_last_line != EXPECTED_VERSION:
        raise AssertionError(
            f'Expected last line of A-version.txt to equal {EXPECTED_VERSION!r}, got {a_last_line!r}'
        )

    print(f'[done] Evidence written to {out_dir} ({len(rows)} case-insensitive paper hit(s)).', flush=True)


if __name__ == '__main__':
    main()
