"""Embed the rebuilt server directly in Paperclip's versions bundle."""
from hashlib import sha256
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import sys

server = Path(sys.argv[1]).read_bytes()
digest = sha256(server).hexdigest()
with ZipFile('work/latest-clip.jar') as src, ZipFile(sys.argv[2], 'w', ZIP_DEFLATED) as out:
    version = src.read('META-INF/versions.list').decode().strip().split('\t')
    api = next(n for n in src.namelist() if '/paper-api/' in n and n.endswith('.jar'))
    original=src.read(api)
    patched=Path(sys.argv[3]).read_bytes()
    version[0] = digest
    version[2] = '1.21.11/ulyx-1.21.11-133.jar'
    for name in src.namelist():
        if name.startswith('META-INF/versions/') or name == 'META-INF/versions.list':
            continue
        data = src.read(name)
        if name==api: data=patched
        if name=='META-INF/libraries.list': data=data.replace(sha256(original).hexdigest().encode(),sha256(patched).hexdigest().encode())
        if name == 'META-INF/patches.list':
            data = b''.join(line for line in data.splitlines(True) if not line.startswith(b'versions\t'))
        out.writestr(name, data)
    out.writestr('META-INF/versions.list', '\t'.join(version)+'\n')
    out.writestr('META-INF/versions/'+version[2], server)
with ZipFile(sys.argv[2]) as check:
    assert check.testzip() is None
    assert sha256(check.read('META-INF/versions/'+version[2])).hexdigest() == digest
