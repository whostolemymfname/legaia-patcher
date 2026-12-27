"""Pin the official RetroAchievements client and build it into our JNI host."""
import hashlib
import os
import shutil
import subprocess
import tarfile
import urllib.request
from pathlib import Path

REV = '1433173220a7eaede6a9ed7a18e94117be1821e0'
SHA = 'da635153d2dab228f3a3ef672bae56a7a6e5f57f1aacd420133521c5d3768cec'
FLAGS = ['-DRC_CLIENT_SUPPORTS_HASH', '-DRC_HASH_NO_ZIP', '-DRC_HASH_NO_ENCRYPTED']


def prepare(cache: Path) -> Path:
    archive = cache/'ra.tar.gz'
    if not archive.exists():
        urllib.request.urlretrieve(f'https://codeload.github.com/RetroAchievements/rcheevos/tar.gz/{REV}', archive)
    if hashlib.sha256(archive.read_bytes()).hexdigest() != SHA:
        raise ValueError('Wrong rcheevos archive. See android/README.md.')
    root = cache/f'rcheevos-{REV}'
    if root.exists():
        shutil.rmtree(root)
    with tarfile.open(archive) as src:
        src.extractall(cache, filter='data')
    # A final award can queue mastery between frames. On unload rcheevos
    # detaches client->game before flushing pending UI events for the old game.
    client = root/'src/rc_client.c'
    code = client.read_bytes()
    marker = (b'static void rc_client_raise_mastery_event(rc_client_t* client, rc_client_subset_info_t* subset)\n'
              b'{\n  rc_client_event_t client_event;\n')
    if code.count(marker) != 1:
        raise ValueError('Unexpected rcheevos mastery event implementation')
    client.write_bytes(code.replace(marker, marker +
        b'\n  /* Mistfall: the game may have been unloaded before the next frame. */\n'
        b'  if (!client->game)\n    return;\n'))
    return root


def sources(root: Path):
    src = root/'src'
    return ([src/(name+'.c') for name in ['rc_client', 'rc_compat', 'rc_util', 'rc_version']] +
            sorted((src/'rapi').glob('*.c')) + sorted((src/'rcheevos').glob('*.c')) +
            [src/'rhash'/(name+'.c') for name in ['hash', 'hash_disc', 'hash_rom', 'md5', 'cdreader']])


def compile_objects(compiler: Path, target: str, root: Path, work: Path):
    objects = work/'rcheevos'
    objects.mkdir(exist_ok=True)
    cc = compiler.with_name('clang.exe' if os.name == 'nt' else 'clang')
    files = sources(root)
    subprocess.run([cc, target, '-std=gnu11', '-O2', '-fPIC', '-fvisibility=hidden', '-DNDEBUG',
                    '-I', root/'include', *FLAGS, '-c', *files], cwd=objects, check=True)
    return [objects/f'{f.stem}.o' for f in files]
