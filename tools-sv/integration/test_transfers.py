"""Run a real hopper probe on disposable localhost worlds after build.py.

Requires PyYAML, a JDK 21 and a caller-provided, accepted Minecraft EULA file.
The plugin is installed only in the fresh temporary test directory.
"""
from pathlib import Path
import os
import shutil
import subprocess
import sys
import tempfile
import zipfile
import yaml

ROOT = Path(__file__).resolve().parents[2]
MODULE = Path(__file__).resolve().parent
VERSION = (ROOT / 'VERSION').read_text().strip()
SERVER = ROOT / f'UlyxSpigot-{VERSION}.jar'


def plugin(target):
    classes = target / 'classes'
    jars = [ROOT / 'work/new-api.jar', *sorted((ROOT / 'smoke/libraries').rglob('*.jar'))]
    subprocess.run(['javac', '-proc:none', '-cp', os.pathsep.join(map(str, jars)),
                    '-d', classes, MODULE / 'TransferProbe.java'], check=True)
    with zipfile.ZipFile(target / 'probe.jar', 'w') as jar:
        for source in classes.rglob('*.class'):
            jar.write(source, source.relative_to(classes))
        jar.writestr('plugin.yml', 'name: TransferProbe\nmain: TransferProbe\nversion: 1.0\napi-version: \'1.21\'\n')
        jar.writestr('META-INF/MANIFEST.MF', 'Manifest-Version: 1.0\npaperweight-mappings-namespace: mojang\n\n')


def probe(folder, restart):
    cmd = ['java', '-Xms128m', '-Xmx768m', '-XX:+UseSerialGC', '-XX:ActiveProcessorCount=2',
           '-Dulyx.disposableProbe=true', '-Dulyx.verifyRestart=' + str(restart).lower(),
           '-jar', 'server.jar', '--nogui']
    if os.geteuid() == 0:
        user = os.environ['PROBE_USER']
        if not restart:
            for file in [folder, *folder.rglob('*')]:
                shutil.chown(file, user=user)
        cmd = ['runuser', '-u', user, '--', shutil.which('java'), *cmd[1:]]
    result = subprocess.run(cmd, cwd=folder, text=True, stdout=subprocess.PIPE,
                            stderr=subprocess.STDOUT, timeout=180)
    lines = result.stdout.splitlines()
    brand = f'UlyxSpigot {VERSION}'
    if (f'Loading {brand} for Minecraft' not in result.stdout or
            f'This server is running UlyxSpigot version {VERSION}' not in result.stdout or
            any('Paper' in line or 'papermc.io/downloads' in line for line in lines)):
        print('\n'.join(line for line in lines if 'paper' in line.lower() or 'UlyxSpigot' in line))
        raise RuntimeError('Unexpected bootstrap or runtime branding')
    expected = ('PASS restart conservation',) if restart else (
        'PASS cancellation, full destination', 'PASS item pickup cancellation, hopper chain')
    if result.returncode or not all(marker in result.stdout for marker in expected) or 'FAIL ' in result.stdout or ' ERROR]' in result.stdout:
        print('\n'.join(lines[-90:]))
        raise RuntimeError('Transfer probe failed')
    print(folder.name, *[line for line in lines if 'PASS ' in line or 'Loading UlyxSpigot ' in line
                        or 'running UlyxSpigot version' in line or 'UlyxSpigot updates:' in line], flush=True)


def main(eula):
    if 'eula=true' not in eula.read_text().splitlines():
        raise SystemExit('Provide a Minecraft eula.txt you have already accepted')
    if os.geteuid() == 0 and not os.environ.get('PROBE_USER'):
        raise SystemExit('Set PROBE_USER to an unprivileged user')
    with tempfile.TemporaryDirectory(prefix='ulyx-probe-') as tmp:
        base = Path(tmp)
        base.chmod(0o711)
        plugin(base)
        for enabled in (False, True):
            folder = base / ('enabled' if enabled else 'baseline')
            (folder / 'plugins').mkdir(parents=True)
            shutil.copyfile(base / 'probe.jar', folder / 'plugins/probe.jar')
            shutil.copyfile(eula, folder / 'eula.txt')
            shutil.copyfile(SERVER, folder / 'server.jar')
            shutil.copytree(ROOT / 'smoke/cache', folder / 'cache')
            (folder / 'server.properties').write_text(
                'server-ip=127.0.0.1\nserver-port=0\nlevel-type=minecraft:flat\n'
                'generator-settings={"layers":[{"block":"minecraft:bedrock","height":1}],"biome":"minecraft:plains"}\n'
                'view-distance=3\nsimulation-distance=3\npause-when-empty-seconds=-1\n'
                'generate-structures=false\nwhite-list=true\nonline-mode=true\n')
            template = ROOT / 'paper-server/src/main/resources/configurations/ulyxspigot.yml'
            config = yaml.safe_load(template.read_text())
            perf = config['performance']
            config['asynchronous']['mob-spawning']['enabled'] = enabled
            config['asynchronous']['tracker']['enabled'] = enabled
            config['asynchronous']['chunks-sending']['enabled'] = enabled
            config['asynchronous']['packet-sending']['enabled'] = enabled
            config['experimental']['reduceChunkMidTickTaskExecution'] = enabled
            config['experimental']['prestartVirtualThreads'] = enabled
            for key in perf['virtual-threads']:
                perf['virtual-threads'][key] = enabled
            perf['hoppers']['idle-backoff']['enabled'] = enabled
            perf['player-autosave-budget']['enabled'] = enabled
            perf['dirty-inventory-tracking'] = enabled
            perf['adaptive-entity-tracking'] = enabled
            perf['adaptive-mob-ai'] = enabled
            perf['chunk-send-budget']['enabled'] = enabled
            perf['redundant-metadata-suppression'] = enabled
            (folder / 'ulyxspigot').mkdir()
            (folder / 'ulyxspigot/ulyxspigot.yml').write_text(yaml.safe_dump(config, sort_keys=False))
            probe(folder, False)
            probe(folder, True)
            shutil.rmtree(folder)


if __name__ == '__main__':
    main(Path(sys.argv[1]))
