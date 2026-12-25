#!/usr/bin/env python3
"""Simple KingHost smoke test for a built UlyxSpigot JAR.

No backup/restore is performed. The built JAR replaces server.jar and is
left in place afterwards. Original plugins, configs and world are not moved.
Only the level-name line in server.properties is temporarily pointed at an
isolated test world; after the test the server is stopped, the test world is
deleted, and level-name is set back to its original value.
"""
from pathlib import Path
import argparse
import hashlib
import json
import os
import re
import secrets
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import zipfile


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


class KingHost:
    def __init__(self, server_id, token):
        self.base = "https://game.kinghost.vn/api/client/servers/" + urllib.parse.quote(server_id, safe="")
        self.token = token
        self.user_agent = "UlyxSpigot/0.1.0 (GitHub Actions; KingHost smoke test)"

    def api(self, path="", data=None, method=None, raw=False, timeout=60):
        attempts = 3 if method in (None, "GET") else 1
        for attempt in range(attempts):
            try:
                return self._request(path, data, method, raw, timeout)
            except (urllib.error.URLError, TimeoutError) as err:
                if attempt + 1 >= attempts:
                    raise RuntimeError(f"KingHost API {path.split('?')[0]} failed: {type(err).__name__}") from None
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
        req = urllib.request.Request(self.base + path, data=body, headers=headers, method=method)
        try:
            with urllib.request.build_opener(NoRedirect).open(req, timeout=timeout) as response:
                payload = response.read()
        except urllib.error.HTTPError as err:
            detail = err.read(240).decode("utf-8", "replace")
            raise RuntimeError(f"KingHost API {path.split('?')[0]} failed: HTTP {err.code}: {detail}") from None
        if raw:
            return payload
        if not payload:
            return None
        try:
            return json.loads(payload.decode("utf-8"))
        except (UnicodeDecodeError, json.JSONDecodeError):
            return payload.decode("utf-8", "replace")

    def server(self):
        return self.api("")["server"]

    def state(self):
        return self.api("/resources")["resources"]["state"]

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
        return str(data["fingerprint"]).lower()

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
        if parsed.scheme != "https" or not parsed.hostname or not parsed.hostname.endswith(".kinghost.vn") or parsed.path != "/upload/file":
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
            detail = err.read(240).decode("utf-8", "replace")
            raise RuntimeError(f"KingHost JAR upload failed: HTTP {err.code}: {detail}") from None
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
        line = raw_line.strip()
        if line.startswith("level-name="):
            return line.split("=", 1)[1].strip() or "world"
    return "world"


def set_level_name(data, level_name):
    if not data:
        return f"level-name={level_name}\n".encode()
    lines = data.decode("utf-8", "replace").splitlines()
    replaced = False
    for index, line in enumerate(lines):
        if line.strip().startswith("level-name=") and not replaced:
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


def wait_for_state(client, wanted, timeout):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        if client.state() == wanted:
            return True
        time.sleep(2)
    return client.state() == wanted


def stop_server(client):
    if client.state() == "offline":
        return
    client.power("stop")
    if wait_for_state(client, "offline", 90):
        return
    client.power("kill")
    if not wait_for_state(client, "offline", 45):
        raise RuntimeError("KingHost server did not reach offline state")


def wait_for_done(client, timeout):
    deadline = time.monotonic() + timeout
    last_log = ""
    while time.monotonic() < deadline:
        time.sleep(3)
        try:
            last_log = client.read_file("logs/latest.log").decode("utf-8", "replace")
        except Exception:
            last_log = ""
        if "Done (" in last_log:
            return last_log
        if client.state() == "offline":
            break
    tail = "\n".join(last_log.splitlines()[-30:])
    raise RuntimeError("Timed out waiting for server Done line. Log tail:\n" + tail)


def tail_lines(text, count=40):
    return "\n".join(text.splitlines()[-count:])


def main(argv=None):
    parser = argparse.ArgumentParser(description="Simple KingHost UlyxSpigot smoke test (no backup/restore)")
    parser.add_argument("--mode", choices=["dry_run", "dry-run", "deploy_test", "deploy-test"], default="dry_run")
    parser.add_argument("--jar")
    parser.add_argument("--server-id")
    parser.add_argument("--start-timeout", type=int, default=300)
    parser.add_argument("--confirm", help="Required for deploy-test: pass the fixed confirmation phrase from the workflow")
    parser.add_argument("--run-id", default=os.environ.get("GITHUB_RUN_ID") or str(int(time.time())))
    args = parser.parse_args(argv)

    deploy = args.mode in ("deploy_test", "deploy-test")
    if deploy and args.confirm != "replace-jar-delete-world":
        parser.error("deploy-test requires --confirm replace-jar-delete-world")

    token = os.environ.get("KINGHOST_API_TOKEN", "").strip()
    server_id = (args.server_id or os.environ.get("KINGHOST_SERVER_ID", "")).strip()
    missing = [name for name, value in [("KINGHOST_API_TOKEN", token), ("KINGHOST_SERVER_ID", server_id)] if not value]
    if missing:
        parser.error("Missing required environment variable(s): " + ", ".join(missing))

    repo_root = Path(__file__).resolve().parents[1]
    jar_path = Path(args.jar) if args.jar else repo_root / f"UlyxSpigot-{Path(repo_root / 'VERSION').read_text().strip()}.jar"
    if not jar_path.is_file() or not zipfile.is_zipfile(jar_path):
        parser.error(f"Built JAR not found or not a zip: {jar_path}")
    jar_data = jar_path.read_bytes()
    jar_sha = sha256_bytes(jar_data)
    print(f"Local JAR: {jar_path.name} sha256={jar_sha} bytes={len(jar_data)}")

    level_name = "ulyxci-" + safe_component(args.run_id)
    client = KingHost(server_id, token)

    # Read-only preflight (used by both modes).
    server = client.server()
    allocation = server.get("allocation") or {}
    state = client.state()
    if state != "offline":
        raise RuntimeError(f"KingHost server must be offline before the test (state={state})")
    root_names = client.names("/")
    properties = client.read_file("server.properties") if "server.properties" in root_names else None
    original_level = get_level_name(properties)
    if level_name in root_names:
        raise RuntimeError(f"Isolated test world name already exists at root: {level_name}")
    print(
        f"Preflight PASS: offline allocation={allocation.get('ip')}:{allocation.get('port')} "
        f"original_level={original_level} test_level={level_name}"
    )

    if not deploy:
        print("Dry run only: would replace server.jar (left in place), point level-name at the test world,")
        print("start once, stop, delete the test world and restore level-name. Nothing was changed.")
        return 0

    failure = None
    test_log = ""
    properties_written = False
    try:
        if "server.jar" in client.names("/"):
            client.delete(["server.jar"])
            if "server.jar" in client.names("/"):
                raise RuntimeError("Could not delete the previous server.jar before upload")
        client.upload_file("server.jar", jar_data)
        print("Uploaded JAR as server.jar (it stays in place after the test; no restore)")

        if "eula.txt" not in client.names("/") or b"eula=true" not in client.read_file("eula.txt"):
            client.write_file("eula.txt", b"eula=true\n")

        if properties is None:
            port = int(allocation.get("port") or 25565)
            client.write_file("server.properties", minimal_properties(level_name, port))
        else:
            client.write_file("server.properties", set_level_name(properties, level_name))
        properties_written = True

        client.power("start")
        print(f"Started KingHost smoke test with isolated world={level_name}")
        test_log = wait_for_done(client, args.start_timeout)
        print("Smoke check PASS: server log contains the Done line")
        time.sleep(3)
        stop_server(client)
        try:
            test_log = client.read_file("logs/latest.log").decode("utf-8", "replace")
        except Exception:
            pass
    except BaseException as err:
        failure = err

    # Cleanup: stop if needed, delete only the test world, revert level-name.
    cleanup_errors = []
    try:
        stop_server(client)
    except BaseException as err:
        cleanup_errors.append(f"stop: {err}")
    # The server also creates <level>_nether and <level>_the_end dimension
    # folders next to the main world folder; all three belong to the test.
    world_dirs = [level_name, level_name + "_nether", level_name + "_the_end"]
    try:
        remaining = [d for d in world_dirs if d in client.names("/")]
        if remaining:
            client.delete(remaining)
            left = [d for d in world_dirs if d in client.names("/")]
            if left:
                cleanup_errors.append(f"test world directories still exist at root: {', '.join(left)} (delete them in the panel)")
    except BaseException as err:
        cleanup_errors.append(f"delete test world: {err}")
    if properties_written:
        try:
            current = client.read_file("server.properties")
            client.write_file("server.properties", set_level_name(current, original_level))
        except BaseException as err:
            cleanup_errors.append(f"restore level-name: {err}")

    if test_log:
        print("--- KingHost test log tail ---")
        print(tail_lines(test_log))

    if failure is not None:
        raise failure
    if cleanup_errors:
        raise RuntimeError("KingHost test finished but cleanup needs attention: " + "; ".join(cleanup_errors))

    if client.state() != "offline":
        raise RuntimeError("KingHost server is not offline after the test")
    if client.fingerprint("server.jar") != jar_sha:
        raise RuntimeError("KingHost server.jar fingerprint differs from the uploaded JAR")
    if any(d in client.names("/") for d in world_dirs):
        raise RuntimeError("Test world directories were not deleted")
    print("PASS: JAR left in place as server.jar, test world deleted, level-name restored, server offline")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
