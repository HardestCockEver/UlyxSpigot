"""Generate pinned Paper inputs locally, then apply the fork's per-file patches."""
import hashlib
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile
import subprocess
import shutil

DEPS = {
    'checker.jar': ('org/checkerframework/checker-qual/3.49.5/checker-qual-3.49.5.jar', '508c83c62c344f6f7ee28f47b88a8797d6116d043bfd1ca0576c828dd1df2880'),
    'annotations.jar': ('org/jetbrains/annotations/26.0.2/annotations-26.0.2.jar', '2037be378980d3ba9333e97955f3b2cde392aa124d04ca73ce2eee6657199297'),
    'jsr305.jar': ('com/google/code/findbugs/jsr305/3.0.2/jsr305-3.0.2.jar', '766ad2a0783f2687962c8ad74ceecc38a28b9f72a2d085ee438b7813e928d0c7'),
    'vf112.jar': ('org/vineflower/vineflower/1.11.2/vineflower-1.11.2.jar','e1e2415e7f78b34960402c4beddfc88e033d7842a23ecd132a8ec2eadd54f6bf'),
    'bstats-base.jar': ('org/bstats/bstats-base/3.2.1/bstats-base-3.2.1.jar','ea9af6291004e1e7b1ae820105c48803f513ffdd0229edfd5f2402ea7e8ff9a0'),
}

def run(*cmd):
    subprocess.run(cmd, check=True)

def prepare():
    for name, (artifact, expected) in DEPS.items():
        target = Path('tools-sv') / name
        if not target.exists():
            part = target.with_suffix('.part')
            run('curl','-fsSL','--retry','3','https://repo.maven.apache.org/maven2/'+artifact,'-o',part)
            if hashlib.sha256(part.read_bytes()).hexdigest() != expected:
                raise ValueError(f'Invalid dependency: {artifact}')
            part.replace(target)
        if hashlib.sha256(target.read_bytes()).hexdigest() != expected:
            raise ValueError(f'Invalid cached dependency: {artifact}')
    generated = Path('work/generated')
    for group in ('paper','extra'):
        names = set(Path(f'tools-sv/{group}.list').read_text().splitlines())
        base = Path('work') / ('base-'+group)
        if not all((base/(n+'.java')).is_file() for n in names):
            with TemporaryDirectory() as tmp:
                subset = Path(tmp)/'classes.jar'
                with ZipFile('work/latest.jar') as src, ZipFile(subset,'w') as out:
                    for n in src.namelist():
                        if n.endswith('.class') and n[:-6].split('$')[0] in names:
                            out.writestr(n,src.read(n))
                run('java','-Xmx380m','-XX:+UseSerialGC','-jar','tools-sv/vf112.jar','--folder','--thread-count=2','--indent-string=    ','--log-level=error',subset,base)
        for n in sorted(names):
            patch = Path('paper-server/patches/sources')/(n+'.java.patch')
            dest = generated/(n+'.java')
            dest.parent.mkdir(exist_ok=True,parents=True)
            shutil.copyfile(base/(n+'.java'),dest)
            if patch.is_file():
                run('patch','-s','--batch','--fuzz=0',dest,patch)
