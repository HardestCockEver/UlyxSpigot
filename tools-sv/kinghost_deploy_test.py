#!/usr/bin/env python3
"""Simple KingHost smoke test and manual stop utility for UlyxSpigot.

No backup/restore is performed. In deploy_test mode, the built JAR replaces
server.jar and is left in place afterwards. Original plugins, configs and world
are not moved. Only the level-name line in server.properties is temporarily
pointed at an isolated test world (ulyxci-<run-id>); after the test the server
is stopped, the test world (and its _nether/_the_end dimensions) are deleted,
and level-name is set back to its original value. Both dry_run and deploy_test
refuse to run unless the panel state is already offline. A separate manual stop
mode (--mode stop --confirm stop-server) brings a running server to offline
without touching files.
"""
from pathlib import Path
import argparse
import hashlib
import http.client
import json
import os
import re
import secrets
import signal
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import zipfile


TRANSIENT_HTTP_CODES = {429, 502, 503, 504}
LEVEL_NAME_RE = re.compile(r"^(\s*level-name\s*=)(.*)$")
SAFE_META_ID_RE = re.compile(r"^[A-Za-z0-9_-]{8,64}$")
IPV4_RE = re.compile(r"^\d{1,3}(?:\.\d{1,3}){3}$")
NON_SECRET_WORDS = {"offline", "starting", "running", "stopping", "minecraft"}


class Redactor:
    """Strips KingHost tokens, server IDs, signed query tokens and node IPs from output."""

    def __init__(self):
        self._literals = set()

    def clear(self):
        self._literals.clear()

    def add(self, value, mask_in_ci=False):
        if not value:
            return
        raw = str(value)
        stripped = raw.strip()
        if stripped.lower() in NON_SECRET_WORDS:
            return
        candidates = (
            raw,
            stripped,
            urllib.parse.quote(stripped, safe=""),
            urllib.parse.quote_plus(stripped),
        )
        for candidate in candidates:
            if candidate and len(candidate) >= 4:
                self._literals.add(candidate)
        if mask_in_ci and os.environ.get("GITHUB_ACTIONS") == "true" and len(stripped) >= 4:
            for line in stripped.splitlines():
                cleaned = line.strip()
                if len(cleaned) >= 4:
                    print(f"::add-mask::{cleaned}", flush=True)

    def register_server_metadata(self, server):
        if not isinstance(server, dict):
            return
        for key in ("uuid", "identifier", "internal_id"):
            val = server.get(key)
            if isinstance(val, str):
                trimmed = val.strip()
                if SAFE_META_ID_RE.fullmatch(trimmed) and trimmed.lower() not in NON_SECRET_WORDS:
                    self.add(trimmed, mask_in_ci=True)
        allocation = server.get("allocation")
        if isinstance(allocation, dict):
            ip = str(allocation.get("ip") or "").strip()
            if ip and ip not in ("0.0.0.0", "127.0.0.1", "::", "::1"):
                if IPV4_RE.fullmatch(ip) or (":" in ip and len(ip) >= 6):
                    self.add(ip, mask_in_ci=True)

    def redact(self, text):
        if text is None:
            return ""
        out = str(text)
        for secret in sorted(self._literals, key=len, reverse=True):
            if secret in out:
                out = out.replace(secret, "[REDACTED]")
        out = re.sub(r"(?i)(Bearer\s+)[A-Za-z0-9._~+/=-]+", r"\1[REDACTED]", out)
        out = re.sub(r"(?i)([?&](?:token|key|api_token|access_token|jwt)=)[^&\s\"']+", r"\1[REDACTED]", out)
        out = re.sub(r"\bptlc_[A-Za-z0-9._-]+\b", "[REDACTED]", out)
        return out


GLOBAL_REDACTOR = Redactor()


class TransientAPIError(RuntimeError):
    """Retryable transport or upstream gateway failure."""


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


class KingHost:
    def __init__(self, server_id, token, redactor=None):
        self.redactor = redactor if redactor is not None else Redactor()
        self.redactor.add(server_id)
        self.redactor.add(token)
        self.base = "https://game.kinghost.vn/api/client/servers/" + urllib.parse.quote(server_id, safe="")
        self.token = token
        self.user_agent = "UlyxSpigot/0.1.0 (GitHub Actions; KingHost smoke test)"

    def api(self, path="", data=None, method=None, raw=False, timeout=60):
        attempts = 3 if method in (None, "GET") else 1
        for attempt in range(attempts):
            try:
                return self._request(path, data, method, raw, timeout)
            except TransientAPIError as err:
                if attempt + 1 >= attempts:
                    raise RuntimeError(self.redactor.redact(err)) from None
                time.sleep(1 + attempt)

    def _request(self, path, data, method, raw, timeout):
        headers = {
            "User-Agent": self.user_agent,
            "Accept": "application/json",
            "Authorization": "Bearer " + self.token,
        }
        body = data
        if isinstance(data, dict):
            body = json.dumps(data).encode()
            headers["Content-Type"] = "application/json"
        elif isinstance(data, str):
            body = data.encode()
        elif isinstance(data, bytes):
            headers["Content-Type"] = "application/octet-stream"
        route = path.split("?", 1)[0] or "/"
        req = urllib.request.Request(self.base + path, data=body, headers=headers, method=method)
        try:
            with urllib.request.build_opener(NoRedirect).open(req, timeout=timeout) as response:
                payload = response.read()
        except urllib.error.HTTPError as err:
            try:
                raw_detail = err.read(240).decode("utf-8", "replace")
            except Exception:
                raw_detail = ""
            detail = " ".join(self.redactor.redact(raw_detail).split())
            msg = f"KingHost API {route} failed: HTTP {err.code}" + (f": {detail}" if detail else "")
            if err.code in TRANSIENT_HTTP_CODES:
                raise TransientAPIError(msg) from None
            raise RuntimeError(msg) from None
        except (urllib.error.URLError, TimeoutError, OSError, http.client.HTTPException) as err:
            reason = getattr(err, "reason", None)
            reason_name = type(reason).__name__ if isinstance(reason, BaseException) else type(err).__name__
            raise TransientAPIError(f"KingHost API {route} failed: {reason_name}") from None
        if raw:
            return payload
        if not payload:
            return None
        try:
            return json.loads(payload.decode("utf-8"))
        except (UnicodeDecodeError, json.JSONDecodeError):
            return payload.decode("utf-8", "replace")

    def server(self):
        data = self.api("")
        if not isinstance(data, dict) or not isinstance(data.get("server"), dict):
            raise RuntimeError("KingHost API / returned unexpected server payload")
        return data["server"]

    def state(self):
        data = self.api("/resources")
        resources = data.get("resources") if isinstance(data, dict) else None
        state = resources.get("state") if isinstance(resources, dict) else None
        if not isinstance(state, str) or not state:
            raise RuntimeError("KingHost API /resources returned unexpected state payload")
        return state

    def names(self, directory="/"):
        data = self.api("/files/list?per_page=100&directory=" + urllib.parse.quote(directory, safe="/"))
        entries = data.get("entries", {}).get("data", []) if isinstance(data, dict) else []
        return [str(entry["name"]) for entry in entries if isinstance(entry, dict) and "name" in entry]

    def read_file(self, path):
        return self.api("/files/contents?file=" + urllib.parse.quote("/" + path, safe="/"), raw=True, timeout=180)

    def write_file(self, path, data):
        self.api("/files/write?file=" + urllib.parse.quote("/" + path, safe="/"), data, "POST")

    def fingerprint(self, path):
        data = self.api("/files/fingerprint?file=/" + urllib.parse.quote(path, safe="/") + "&algorithm=sha256")
        fp = data.get("fingerprint") if isinstance(data, dict) else None
        if not isinstance(fp, str) or not fp:
            raise RuntimeError("KingHost API /files/fingerprint returned unexpected payload")
        return fp.lower()

    def delete(self, paths):
        # KingHost answers 405 to DELETE on this route; POST with the same
        # body works (verified against a throwaway probe file).
        self.api("/files/delete", {"root": "/", "files": list(paths)}, "POST")

    def power(self, action):
        self.api("/power", {"action": action}, "POST")

    def upload_file(self, filename, data):
        info = self.api("/files/upload")
        url = info.get("url") if isinstance(info, dict) else None
        if not url:
            raise RuntimeError("KingHost upload URL was not returned")
        parsed = urllib.parse.urlsplit(url)
        if (
            parsed.scheme != "https"
            or not parsed.hostname
            or not parsed.hostname.endswith(".kinghost.vn")
            or parsed.path != "/upload/file"
        ):
            raise RuntimeError("Refusing unexpected KingHost upload URL")
        boundary = secrets.token_hex(20)
        body = (
            f"--{boundary}\r\n"
            f'Content-Disposition: form-data; name="files"; filename="{filename}"\r\n'
            "Content-Type: application/octet-stream\r\n\r\n"
        ).encode() + data + f"\r\n--{boundary}--\r\n".encode()
        req = urllib.request.Request(
            url + "&directory=%2F",
            data=body,
            headers={"Content-Type": f"multipart/form-data; boundary={boundary}", "User-Agent": self.user_agent},
            method="POST",
        )
        try:
            with urllib.request.build_opener(NoRedirect).open(req, timeout=350) as response:
                response.read()
        except urllib.error.HTTPError as err:
            try:
                raw_detail = err.read(240).decode("utf-8", "replace")
            except Exception:
                raw_detail = ""
            detail = " ".join(self.redactor.redact(raw_detail).split())
            msg = f"KingHost JAR upload failed: HTTP {err.code}" + (f": {detail}" if detail else "")
            raise RuntimeError(msg) from None
        except (urllib.error.URLError, TimeoutError, OSError, http.client.HTTPException) as err:
            reason = getattr(err, "reason", None)
            reason_name = type(reason).__name__ if isinstance(reason, BaseException) else type(err).__name__
            raise RuntimeError(f"KingHost JAR upload failed: {reason_name}") from None
        expected = hashlib.sha256(data).hexdigest()
        actual = self.fingerprint(filename)
        if actual != expected:
            raise RuntimeError(f"Uploaded JAR fingerprint mismatch: expected {expected}, got {actual}")


def sha256_bytes(data):
    return hashlib.sha256(data).hexdigest()


def safe_component(value):
    cleaned = re.sub(r"[^A-Za-z0-9_-]+", "-", value).strip("-")
    return (cleaned or str(int(time.time())))[:48]


def get_level_name(data):
    if not data:
        return "world"
    for raw_line in data.decode("utf-8", "replace").splitlines():
        stripped = raw_line.lstrip()
        if stripped.startswith(("#", "!")):
            continue
        match = LEVEL_NAME_RE.match(raw_line)
        if match:
            return match.group(2).strip() or "world"
    return "world"


def set_level_name(data, level_name):
    if not data:
        return f"level-name={level_name}\n".encode()
    lines = data.decode("utf-8", "replace").splitlines()
    replaced = False
    for index, line in enumerate(lines):
        stripped = line.lstrip()
        if stripped.startswith(("#", "!")):
            continue
        if LEVEL_NAME_RE.match(line) and not replaced:
            lines[index] = f"level-name={level_name}"
            replaced = True
    if not replaced:
        lines.append(f"level-name={level_name}")
    return ("\n".join(lines).rstrip() + "\n").encode()


def minimal_properties(level_name, port):
    return (
        f"level-name={level_name}\n"
        "level-seed=\n"
        "server-ip=0.0.0.0\n"
        f"server-port={port}\n"
        "online-mode=false\n"
        "max-players=20\n"
        "view-distance=6\n"
        "simulation-distance=4\n"
        "motd=A Minecraft Server\n"
    ).encode()


def validate_temp_world_targets(targets, original_level):
    protected = {original_level, original_level + "_nether", original_level + "_the_end"}
    for name in targets:
        if (
            not isinstance(name, str)
            or not name.startswith("ulyxci-")
            or "/" in name
            or "\\" in name
            or ".." in name
            or name in protected
        ):
            raise RuntimeError(f"Refusing unsafe temporary world directory target: {name}")


def wait_for_state(client, wanted, timeout, poll_interval=2):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        try:
            if client.state() == wanted:
                return True
        except Exception:
            pass
        remaining = deadline - time.monotonic()
        if remaining <= 0:
            break
        time.sleep(min(poll_interval, remaining))
    try:
        return client.state() == wanted
    except Exception:
        return False


def stop_server(client, stop_timeout=90, kill_timeout=45):
    try:
        if client.state() == "offline":
            return
    except Exception:
        pass

    stop_err = None
    try:
        client.power("stop")
    except Exception as err:
        stop_err = err

    if wait_for_state(client, "offline", stop_timeout):
        return

    kill_err = None
    try:
        client.power("kill")
    except Exception as err:
        kill_err = err

    if wait_for_state(client, "offline", kill_timeout):
        return

    try:
        state_desc = client.state()
    except Exception as err:
        state_desc = f"unreachable ({client.redactor.redact(err)})"

    details = [f"state={state_desc}"]
    if stop_err is not None:
        details.append(f"stop_error={client.redactor.redact(stop_err)}")
    if kill_err is not None:
        details.append(f"kill_error={client.redactor.redact(kill_err)}")
    raise RuntimeError("KingHost server did not reach offline state (" + ", ".join(details) + ")")


def is_current_run_done(log_text, level_name):
    if "Done (" not in log_text:
        return False
    if not level_name:
        return True
    marker_pos = log_text.find(level_name)
    if marker_pos < 0:
        return False
    return "Done (" in log_text[marker_pos:]


def wait_for_done(client, timeout, level_name, pre_start_log_sha=None, poll_interval=3, start_grace=20):
    started_at = time.monotonic()
    deadline = started_at + timeout
    grace_deadline = started_at + min(start_grace, timeout)
    saw_active = False
    fresh_log = ""
    exited_early = False

    while time.monotonic() < deadline:
        remaining = deadline - time.monotonic()
        if remaining <= 0:
            break
        time.sleep(min(poll_interval, remaining))

        try:
            raw_log = client.read_file("logs/latest.log")
        except Exception:
            raw_log = None

        if raw_log is not None and (pre_start_log_sha is None or sha256_bytes(raw_log) != pre_start_log_sha):
            fresh_log = raw_log.decode("utf-8", "replace")
            if is_current_run_done(fresh_log, level_name):
                return fresh_log

        try:
            current_state = client.state()
        except Exception:
            current_state = None

        if current_state and current_state != "offline":
            saw_active = True
        elif current_state == "offline":
            if saw_active or fresh_log or time.monotonic() >= grace_deadline:
                exited_early = True
                break

    if fresh_log:
        tail = client.redactor.redact("\n".join(fresh_log.splitlines()[-30:]))
        reason = "Server exited to offline before logging Done line" if exited_early else "Timed out waiting for server Done line"
        raise RuntimeError(f"{reason}. Log tail:\n{tail}")

    reason = (
        "Server exited to offline before updating logs/latest.log"
        if exited_early
        else "Timed out waiting for server Done line (logs/latest.log was not updated)"
    )
    raise RuntimeError(reason)


def tail_lines(text, count=40):
    return "\n".join(text.splitlines()[-count:])


class SigtermInterrupt(BaseException):
    pass


def main(argv=None):
    parser = argparse.ArgumentParser(description="Simple KingHost UlyxSpigot smoke test (no backup/restore)")
    parser.add_argument(
        "--mode",
        choices=["dry_run", "dry-run", "deploy_test", "deploy-test", "stop"],
        default="dry_run",
    )
    parser.add_argument("--jar")
    parser.add_argument("--start-timeout", type=int, default=300)
    parser.add_argument(
        "--confirm",
        help="Required confirmation phrase for deploy_test (replace-jar-delete-world) or stop (stop-server)",
    )
    parser.add_argument("--run-id", default=os.environ.get("GITHUB_RUN_ID") or str(int(time.time())))
    args = parser.parse_args(argv)

    stop_only = args.mode == "stop"
    deploy = args.mode in ("deploy_test", "deploy-test")

    if deploy and args.confirm != "replace-jar-delete-world":
        parser.error("deploy-test requires --confirm replace-jar-delete-world")
    if stop_only and args.confirm != "stop-server":
        parser.error("stop requires --confirm stop-server")
    if not stop_only and args.start_timeout <= 0:
        parser.error("--start-timeout must be positive")

    raw_token = os.environ.get("KINGHOST_API_TOKEN", "")
    raw_server_id = os.environ.get("KINGHOST_SERVER_ID", "")
    token = raw_token.strip()
    server_id = raw_server_id.strip()
    missing = [name for name, value in [("KINGHOST_API_TOKEN", token), ("KINGHOST_SERVER_ID", server_id)] if not value]
    if missing:
        parser.error("Missing required environment variable(s): " + ", ".join(missing))

    redactor = GLOBAL_REDACTOR
    redactor.clear()
    redactor.add(raw_token, mask_in_ci=True)
    redactor.add(raw_server_id, mask_in_ci=True)
    client = KingHost(server_id, token, redactor=redactor)

    if stop_only:
        try:
            redactor.register_server_metadata(client.server())
        except Exception:
            pass
        initial_state = client.state()
        if initial_state == "offline":
            print("Stop mode: KingHost server is already offline. Nothing was changed.")
            return 0
        print(redactor.redact(f"Stop mode: KingHost server state={initial_state}; stopping and waiting for offline..."))
        stop_server(client)
        final_state = client.state()
        if final_state != "offline":
            raise RuntimeError(redactor.redact(f"KingHost server is not offline after stop (state={final_state})"))
        print(redactor.redact(f"PASS: KingHost server stopped cleanly (previous_state={initial_state}, current_state=offline)"))
        return 0

    repo_root = Path(__file__).resolve().parents[1]
    jar_path = Path(args.jar) if args.jar else repo_root / f"UlyxSpigot-1.21.11-{Path(repo_root / 'VERSION').read_text().strip()}.jar"
    if not jar_path.is_file() or not zipfile.is_zipfile(jar_path):
        parser.error(f"Built JAR not found or not a zip: {jar_path}")
    jar_data = jar_path.read_bytes()
    jar_sha = sha256_bytes(jar_data)
    print(f"Local JAR: {jar_path.name} sha256={jar_sha} bytes={len(jar_data)}")

    level_name = "ulyxci-" + safe_component(args.run_id)
    world_dirs = [level_name, level_name + "_nether", level_name + "_the_end"]

    # Read-only preflight (used by both dry_run and deploy_test).
    server = client.server()
    redactor.register_server_metadata(server)
    allocation = server.get("allocation") or {}
    state = client.state()
    if state != "offline":
        raise RuntimeError(redactor.redact(f"KingHost server must be offline before the test (state={state})"))
    root_names = client.names("/")
    properties = client.read_file("server.properties") if "server.properties" in root_names else None
    original_level = get_level_name(properties)
    validate_temp_world_targets(world_dirs, original_level)
    existing_worlds = [d for d in world_dirs if d in root_names]
    if existing_worlds:
        raise RuntimeError(f"Isolated test world directory already exists at root: {', '.join(existing_worlds)}")
    alloc_status = "configured" if allocation.get("port") else "default"
    print(
        redactor.redact(
            f"Preflight PASS: state=offline allocation={alloc_status} "
            f"original_level={original_level} test_level={level_name}"
        )
    )

    if not deploy:
        print("Dry run only: would replace server.jar (left in place), point level-name at the test world,")
        print("start once, stop, delete the test world and restore level-name. Nothing was changed.")
        return 0

    failure = None
    test_log = ""
    jar_deleted = False
    jar_uploaded = False
    properties_dirty = False
    cleanup_errors = []
    leftovers = []
    final_state = "unknown"
    restored_level = original_level
    remaining_worlds = []
    jar_status = "untouched"

    prev_sigterm = None
    sigterm_installed = False
    if hasattr(signal, "SIGTERM"):
        def _handle_sigterm(signum, frame):
            signal.signal(signal.SIGTERM, signal.SIG_IGN)
            raise SigtermInterrupt("Received SIGTERM during deploy_test; running emergency cleanup")

        try:
            prev_sigterm = signal.signal(signal.SIGTERM, _handle_sigterm)
            sigterm_installed = True
        except (ValueError, OSError):
            sigterm_installed = False

    try:
        if "server.jar" in client.names("/"):
            jar_deleted = True
            client.delete(["server.jar"])
            if "server.jar" in client.names("/"):
                raise RuntimeError("Could not delete the previous server.jar before upload")
        client.upload_file("server.jar", jar_data)
        jar_uploaded = True
        print("Uploaded JAR as server.jar (it stays in place after the test; no restore)")

        if "eula.txt" not in client.names("/") or b"eula=true" not in client.read_file("eula.txt"):
            client.write_file("eula.txt", b"eula=true\n")

        properties_dirty = True
        if properties is None:
            port = int(allocation.get("port") or 25565)
            client.write_file("server.properties", minimal_properties(level_name, port))
        else:
            client.write_file("server.properties", set_level_name(properties, level_name))

        pre_start_log_sha = None
        try:
            old_log = client.read_file("logs/latest.log")
            if old_log is not None:
                pre_start_log_sha = sha256_bytes(old_log)
        except Exception:
            pre_start_log_sha = None

        client.power("start")
        print(f"Started KingHost smoke test with isolated world={level_name}")
        test_log = wait_for_done(client, args.start_timeout, level_name, pre_start_log_sha=pre_start_log_sha)
        print("Smoke check PASS: server log contains the Done line")
        time.sleep(3)
        stop_server(client)
        try:
            raw_after = client.read_file("logs/latest.log")
            if raw_after is not None and (pre_start_log_sha is None or sha256_bytes(raw_after) != pre_start_log_sha):
                test_log = raw_after.decode("utf-8", "replace")
        except Exception:
            pass
    except BaseException as err:
        failure = err
    finally:
        if sigterm_installed:
            try:
                signal.signal(signal.SIGTERM, signal.SIG_IGN)
            except (ValueError, OSError):
                pass

        # 1. Always stop the server to offline first.
        try:
            stop_server(client)
            final_state = client.state()
        except BaseException as err:
            cleanup_errors.append(f"stop: {redactor.redact(err)}")
            try:
                final_state = client.state()
            except BaseException:
                final_state = "unknown"
        if final_state != "offline":
            leftovers.append(f"panel_state={final_state} (expected offline; stop server manually in KingHost panel)")

        # 2. Restore level-name in server.properties if it was touched (or attempted).
        if properties_dirty:
            restored_level = "unknown"
            try:
                if properties is not None:
                    payload_to_restore = set_level_name(properties, original_level)
                else:
                    payload_to_restore = minimal_properties(original_level, int(allocation.get("port") or 25565))
                try:
                    client.write_file("server.properties", payload_to_restore)
                except Exception:
                    time.sleep(2)
                    client.write_file("server.properties", payload_to_restore)
                verified_props = client.read_file("server.properties")
                restored_level = get_level_name(verified_props)
                if restored_level != original_level:
                    cleanup_errors.append(
                        f"restore level-name mismatch: expected {original_level}, got {restored_level}"
                    )
                elif verified_props is None or sha256_bytes(verified_props) != sha256_bytes(payload_to_restore):
                    cleanup_errors.append("restore server.properties sha256 mismatch against RAM preflight snapshot")
            except BaseException as err:
                cleanup_errors.append(f"restore level-name: {redactor.redact(err)}")
                try:
                    restored_level = get_level_name(client.read_file("server.properties"))
                except BaseException:
                    restored_level = "unknown"
            if restored_level != original_level:
                leftovers.append(
                    f"server.properties level-name={restored_level} (expected {original_level}; restore manually before starting server)"
                )

        # 3. Delete only the isolated temporary world directories (<w>, <w>_nether, <w>_the_end).
        # The server creates dimension folders next to the main world folder; all three belong to the test.
        worlds_verified_clean = False
        try:
            validate_temp_world_targets(world_dirs, original_level)
            present = [d for d in world_dirs if d in client.names("/")]
            batch_err = None
            per_dir_errors = []
            if present:
                try:
                    client.delete(present)
                except Exception as err:
                    batch_err = err
                still_there = [d for d in world_dirs if d in client.names("/")]
                if still_there:
                    time.sleep(1)
                    for folder in still_there:
                        try:
                            client.delete([folder])
                        except Exception as sub_err:
                            per_dir_errors.append(f"{folder}: {redactor.redact(sub_err)}")
            after_names = client.names("/")
            remaining_worlds = [d for d in world_dirs if d in after_names]
            worlds_verified_clean = not remaining_worlds
            if remaining_worlds:
                err_parts = [f"test world directories still exist at root: {', '.join(remaining_worlds)}"]
                if batch_err is not None:
                    err_parts.append(f"batch={redactor.redact(batch_err)}")
                if per_dir_errors:
                    err_parts.append("per-dir=" + ", ".join(per_dir_errors))
                cleanup_errors.append(" (".join([err_parts[0], "; ".join(err_parts[1:])]) + ")" if len(err_parts) > 1 else err_parts[0])
        except BaseException as err:
            cleanup_errors.append(f"delete test world: {redactor.redact(err)}")
            try:
                after_names = client.names("/")
                remaining_worlds = [d for d in world_dirs if d in after_names]
                worlds_verified_clean = not remaining_worlds
            except BaseException:
                remaining_worlds = list(world_dirs)
                worlds_verified_clean = False
        if not worlds_verified_clean:
            leftovers.append(
                f"temp_world_dirs={', '.join(remaining_worlds)} (verify/delete at root in KingHost panel)"
            )

        # 4. Verify server.jar status if it was deleted/uploaded during this run.
        if jar_deleted or jar_uploaded:
            try:
                if "server.jar" not in client.names("/"):
                    jar_status = "MISSING"
                    leftovers.append(
                        "server.jar=MISSING (previous server.jar was deleted before upload completed; re-run deploy_test before starting server)"
                    )
                elif client.fingerprint("server.jar") != jar_sha:
                    jar_status = "FINGERPRINT_MISMATCH"
                    leftovers.append(
                        "server.jar=FINGERPRINT_MISMATCH (uploaded server.jar sha256 does not match built JAR; re-run deploy_test before starting server)"
                    )
                else:
                    jar_status = f"ok (sha256={jar_sha})"
            except BaseException as err:
                jar_status = f"unverified ({redactor.redact(err)})"
                cleanup_errors.append(f"verify server.jar: {redactor.redact(err)}")
                leftovers.append(f"server.jar={jar_status}")

        if sigterm_installed and prev_sigterm is not None:
            try:
                signal.signal(signal.SIGTERM, prev_sigterm)
            except (ValueError, OSError):
                pass

        print(
            redactor.redact(
                f"Post-test state: panel={final_state} level-name={restored_level} "
                f"server.jar={jar_status} remaining_temp_worlds={','.join(remaining_worlds) if remaining_worlds else 'none'}"
            )
        )

    if test_log:
        print("--- KingHost test log tail ---")
        print(redactor.redact(tail_lines(test_log)))

    if failure is not None or cleanup_errors or leftovers:
        parts = []
        if failure is not None:
            parts.append(f"test failed: {redactor.redact(failure)}")
        if cleanup_errors:
            parts.append("cleanup errors: " + "; ".join(redactor.redact(e) for e in cleanup_errors))
        if leftovers:
            parts.append(
                "REMAINING ITEMS REQUIRING OPERATOR ATTENTION: "
                + "; ".join(redactor.redact(item) for item in leftovers)
            )
        else:
            parts.append(
                f"cleanup verified safe state (panel={final_state}, level-name={restored_level}, "
                f"remaining_temp_worlds=none, server.jar={jar_status})"
            )
        if isinstance(failure, (KeyboardInterrupt, SystemExit)) and not cleanup_errors and not leftovers:
            raise failure
        raise RuntimeError(" | ".join(parts))

    print("PASS: JAR left in place as server.jar, test world deleted, level-name restored, server offline")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except BaseException as exc:
        if isinstance(exc, SystemExit):
            raise
        print(f"ERROR: {GLOBAL_REDACTOR.redact(exc)}", file=sys.stderr)
        raise SystemExit(1)
