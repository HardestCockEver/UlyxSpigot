from pathlib import Path
import os, subprocess, tempfile, zipfile, io, hashlib

os.chdir(Path(__file__).resolve().parent)
version = Path('VERSION').read_text().strip()

def run(*args, **kwargs):
    if subprocess.run(args, **kwargs).returncode:
        raise SystemExit(1)

def overlay(base, target, *roots):
    files = {f.relative_to(root).as_posix():f for root in roots for f in root.rglob('*') if f.is_file()}
    with zipfile.ZipFile(base) as src, zipfile.ZipFile(target,'w',zipfile.ZIP_DEFLATED) as dst:
        for n in src.namelist():
            if n not in files: dst.writestr(n,src.read(n))
        for n,f in files.items(): dst.write(f,n)

def check(path,digest):
    if hashlib.sha256(Path(path).read_bytes()).hexdigest()!=digest: raise ValueError(path)

clip_hash='2b1e11c038d4ea44d7932c3bbd00c41b120f7e5b7824dd008fdc4dd18e5e8db1'
server_hash='266aa45b40bb0d27f10d22a148f878bb0b6f3ed7789dbc1a55fb849abe41bd3a'
clip_file=Path('work/latest-clip.jar')
server_file=Path('work/latest.jar')
clip_file.parent.mkdir(exist_ok=True)
if not clip_file.exists():
    url=f'https://fill-data.papermc.io/v1/objects/{clip_hash}/paper-1.21.11-133.jar'
    tmp_file=clip_file.with_suffix('.part')
    run('curl','-fLsS','--retry','3','-A',f'UlyxSpigot/{version} (Paper fork build)',url,'-o',tmp_file)
    check(tmp_file,clip_hash)
    tmp_file.replace(clip_file)
check(clip_file,clip_hash)
if not server_file.exists() or not Path('smoke/libraries').exists():
    import shutil
    cache=Path('smoke/cache')
    cache.mkdir(parents=True,exist_ok=True)
    with zipfile.ZipFile(clip_file) as clip:
        digest,url,name=clip.read('META-INF/download-context').decode().strip().split('\t')
    if not (cache/name).exists():
        run('curl','-fLsS','--retry','3',url,'-o',cache/'mojang.part')
        check(cache/'mojang.part',digest)
        (cache/'mojang.part').replace(cache/name)
    run('java','-Xmx320m','-Dpaperclip.patchonly=true','-jar','../work/latest-clip.jar',cwd='smoke')
    shutil.copyfile('smoke/versions/1.21.11/paper-1.21.11.jar',server_file)
check(server_file,server_hash)
import sys
sys.path.insert(0, str(Path("tools-sv").resolve()))
from materialize import prepare
prepare()
libs = [str(p) for p in Path('smoke/libraries').rglob('*.jar') if 'paper-api-' not in p.name]
libs += ['tools-sv/'+n+'.jar' for n in ('checker','annotations','jsr305','bstats-base')]
main = Path('paper-server/src/main')
api = Path('paper-api/src/main/java')
files = [Path(s) for s in Path('tools-sv/sources.txt').read_text().splitlines()]
with tempfile.TemporaryDirectory() as tmp:
    root=Path(tmp)
    with zipfile.ZipFile('work/latest-clip.jar') as clip:
        original=clip.read(next(n for n in clip.namelist() if '/paper-api/' in n and n.endswith('.jar')))
    (root/'api.jar').write_bytes(original)
    javac=['javac','-J-Xmx560m','-J-XX:+UseSerialGC','-proc:none','-parameters','-nowarn','-Xmaxerrs','400','--add-modules','jdk.incubator.vector']
    run(*javac,'-cp',':'.join([str(root/'api.jar'),*libs]),'-d',root/'api',*api.glob('gg/pufferfish/pufferfish/simd/*.java'),api/'org/bukkit/map/MapPalette.java')
    tool_cp = ':'.join([str(root/'api.jar'),*libs])
    run('javac','-proc:none','-cp',tool_cp,'-d',root,'tools-sv/BrandOutput.java')
    run('java','-Xmx128m','-cp',str(root)+':'+tool_cp,'BrandOutput',root/'api.jar',root/'api')
    overlay(io.BytesIO(original),'work/new-api.jar',root/'api')
    cp='work/new-api.jar:'+':'.join(libs)
    run(*javac,'-cp','work/latest.jar:'+cp,'-d',root/'server',*files)
    run('java','-Xmx128m','-cp',str(root)+':'+cp,'BrandOutput','work/latest.jar',root/'server',version)
    bstats_root = root/'bstats'
    with zipfile.ZipFile('tools-sv/bstats-base.jar') as bstats:
        for name in bstats.namelist():
            if not name.endswith('.class') or name.startswith('META-INF/'):
                continue
            target = bstats_root / name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(bstats.read(name))
    license_file = Path('licenses/BSTATS-LICENSE.txt')
    if license_file.is_file():
        license_target = bstats_root / 'META-INF/licenses/bStats-LICENSE.txt'
        license_target.parent.mkdir(parents=True, exist_ok=True)
        license_target.write_bytes(license_file.read_bytes())
    overlay('work/latest.jar','work/source.jar',root/'server',root/'resources',bstats_root)
    for name in ('ulyxspigot','pufferfish'):
        with zipfile.ZipFile('work/source.jar','a') as jar:
            jar.write(main/f'resources/configurations/{name}.yml',f'configurations/{name}.yml')
    run('javac','-proc:none','-cp',cp,'-d',root,'tools-sv/Verify.java','tools-sv/ApiCheck.java')
    run('java','-Xmx160m','-cp',str(root)+':'+cp,'ApiCheck','work/latest.jar','work/source.jar')
    run('java','-Xmx160m','-cp',str(root)+':'+cp,'ApiCheck',root/'api.jar','work/new-api.jar')
    run('java','-Xmx350m','-Xverify:all','--add-modules','jdk.incubator.vector','-cp',str(root)+':work/source.jar:'+cp,'Verify',root/'server',root/'api')
    target=f'UlyxSpigot-{version}.jar'
    run('python3','tools-sv/package.py','work/source.jar',target,'work/new-api.jar')
    output = subprocess.check_output(['java','-Xmx320m','-jar','../'+target,'--version'],cwd='smoke',text=True)
    print(output.strip())
    if output.strip().splitlines()[-1] != version:
        raise ValueError('Unexpected server version')
    print('Compiled',len(files),'server sources and SIMD API')
