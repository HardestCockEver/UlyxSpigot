#!/usr/bin/env python3
"""Collect full bootstrap, CLI, console, status-ping, and error evidence for UlyxSpigot.

Each scenario executes inside an isolated tempfile.TemporaryDirectory().
EULA acceptance is written solely inside disposable temporary directories on the
runner for Scenarios D and E and is never written to the repository workspace.
"""
from __future__ import annotations

import argparse
import fnmatch
import hashlib
import json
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
MC_1_21_11_PROTOCOL = 774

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
        pack_varint(MC_1_21_11_PROTOCOL)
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
        return ('python', [sys.executable, str(py_entry)], probe_dir)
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


def run_scenario_d(abs_jar: Path, out_dir: Path, run_probe: bool) -> dict[str, object]:
    print('[Scenario D] Preparing full startup, version command, status ping, and clean stop...', flush=True)
    hook = resolve_brand_probe_hook() if run_probe else None
    prepare_brand_probe_deps(hook)

    port = pick_free_port()
    probe_status = 'disabled (--no-probe)' if not run_probe else ('not present' if hook is None else 'pending')
    status_json_parsed: dict[str, object] = {}

    with tempfile.TemporaryDirectory(prefix='ulyx-ev-D-') as tmp:
        tmp_path = Path(tmp)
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

            if hook is not None:
                _, hook_cmd, _ = hook
                full_hook_cmd = [*hook_cmd, '--port', str(port), '--out', str(out_dir.resolve())]
                print(f'[Scenario D] Running brand_probe hook: {" ".join(full_hook_cmd)}', flush=True)
                hook_res = subprocess.run(
                    full_hook_cmd,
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
                (out_dir / 'D-brand-probe.log').write_text(hook_res.stdout, encoding='utf-8')
                if hook_res.returncode != 0:
                    raise RuntimeError(
                        f'brand_probe hook failed with exit {hook_res.returncode}:\n{hook_res.stdout}'
                    )
                probe_status = f'executed ({Path(hook_cmd[1]).name})'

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
            (tmp_path / 'config' / 'paper-global.yml', out_dir / 'D-paper-global.yml'),
            (tmp_path / 'config' / 'paper-world-defaults.yml', out_dir / 'D-paper-world-defaults.yml'),
            (tmp_path / 'ulyxspigot' / 'ulyxspigot.yml', out_dir / 'D-ulyxspigot.yml'),
        ]
        for src_path, dst_path in copy_map:
            if src_path.is_file():
                shutil.copyfile(src_path, dst_path)

    return {
        'port': port,
        'probe_status': probe_status,
        'status_ping': status_json_parsed,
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
    """Locate ASM JARs from smoke/libraries (after build.py) or extract from outer JAR."""
    smoke_libs = REPO_ROOT / 'smoke' / 'libraries'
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
    if filename in ('paper-hits.tsv', 'brand-scan.tsv', 'SUMMARY.md'):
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
        scanned_flag = 'yes' if st['scanned'] else 'no (config snapshot)'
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


def main() -> None:
    parser = argparse.ArgumentParser(description='Collect UlyxSpigot bootstrap & runtime branding evidence.')
    parser.add_argument('--jar', default=f'UlyxSpigot-{EXPECTED_VERSION}.jar', help='Path to built UlyxSpigot JAR')
    parser.add_argument('--out', default='evidence', help='Directory to write evidence artifacts')
    parser.add_argument('--no-boot', action='store_true', help='Skip server startup scenarios C, D, and E')
    parser.add_argument('--no-probe', action='store_true', help='Skip optional tools-sv/brand_probe hook in Scenario D')
    args = parser.parse_args()

    abs_jar = Path(args.jar).resolve()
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
