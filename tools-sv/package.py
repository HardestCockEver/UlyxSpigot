"""Embed the rebuilt server directly in Paperclip's versions bundle."""
from hashlib import sha256
from pathlib import Path
import sys
from zipfile import ZIP_DEFLATED, ZipFile

if len(sys.argv) != 6:
    raise SystemExit(
        "Usage: package.py <clip_jar> <source_jar> <output_jar> <new_api_jar> <bundle_version_entry>"
    )

clip_jar, source_jar, output_jar, new_api_jar, bundle_version_entry = sys.argv[1:6]
server = Path(source_jar).read_bytes()
digest = sha256(server).hexdigest()
patched = Path(new_api_jar).read_bytes()

with ZipFile(clip_jar) as src, ZipFile(output_jar, "w", ZIP_DEFLATED) as out:
    version = src.read("META-INF/versions.list").decode().strip().split("\t")
    api = next(n for n in src.namelist() if ("/paper-api/" in n or "/purpur-api/" in n) and n.endswith(".jar"))
    original = src.read(api)
    version[0] = digest
    version[2] = bundle_version_entry
    for name in src.namelist():
        if name.startswith("META-INF/versions/") or name == "META-INF/versions.list":
            continue
        data = src.read(name)
        if name == api:
            data = patched
        if name == "META-INF/libraries.list":
            data = data.replace(
                sha256(original).hexdigest().encode(),
                sha256(patched).hexdigest().encode(),
            )
        if name == "META-INF/patches.list":
            data = b"".join(line for line in data.splitlines(True) if not line.startswith(b"versions\t"))
        out.writestr(name, data)
    out.writestr("META-INF/versions.list", "\t".join(version) + "\n")
    out.writestr("META-INF/versions/" + version[2], server)

with ZipFile(output_jar) as check:
    assert check.testzip() is None
    assert sha256(check.read("META-INF/versions/" + version[2])).hexdigest() == digest
