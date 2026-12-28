"""Build the bundled ARM64 emulator and its JNI host, then stage APK assets."""
import os
from pathlib import Path
import subprocess
import shutil

from . import achievements, prepare_core

HERE = Path(__file__).resolve().parent
ABI = 'arm64-v8a'
API = 26


def notices(source: Path, rc: Path) -> str:
    header = (source / 'dep/libretro-common/include/libretro.h').read_text(encoding='utf-8')
    notice, end, _ = header.partition('*/')
    if not end or 'Permission is hereby granted' not in notice:
        raise ValueError('Missing libretro header notice')
    return '\n\n'.join((
        'SwanStation and DuckStation contributors\n'
        'GNU General Public License, version 3\n'
        f'https://github.com/libretro/swanstation/tree/{prepare_core.REV}\n'
        'Mistfall changes, 2026-12-28: add a read-only CHD cursor, report the disc and active renderer, report texture matches and indexed GPU batches by page, draw temporary battle portraits and retain their original scale from the game’s projected enemy polygons, observe opt-in PS1 GPU transfers and texture page usage, decode local palette previews, optimize lookups and discover stable 3D texture pages and render automatic and manual indexed replacements with an on-demand 96 MiB GPU cache, clear display borders to opaque black, fix VRAM readback when switching scales, and name the '
        'shared library libswancore.so. See android/native/prepare_core.py in Mistfall.',
        (source / 'LICENSE').read_text(encoding='utf-8').strip(),
        'OpenBIOS (PCSX-Redux)\n' +
        (source / 'dep/openbios/LICENSE.txt').read_text(encoding='utf-8').strip(),
        f'Official rcheevos client · https://github.com/RetroAchievements/rcheevos/tree/{achievements.REV}\n' +
        'Mistfall change to src/rc_client.c: skip a pending mastery notification after game unload.\n' +
        (rc / 'LICENSE').read_text(encoding='utf-8').strip(),
        'libretro API header\n' + notice + end,
    )) + '\n'


def build(ndk: Path, cache: Path, stage: Path) -> None:
    """Use NDK r27d and CMake. Keep all intermediate files outside the APK tree."""
    ndk, cache, stage = (Path(p).resolve() for p in (ndk, cache, stage))
    suffix = '.exe' if os.name == 'nt' else ''
    toolchain = ndk / 'build/cmake/android.toolchain.cmake'
    drivers = list((ndk / 'toolchains/llvm/prebuilt').glob('*/bin/clang++' + suffix))
    if not toolchain.is_file() or len(drivers) != 1:
        raise FileNotFoundError(f'Expected an Android NDK toolchain in {ndk}')
    compiler = drivers[0]
    strip = compiler.with_name('llvm-strip' + suffix)
    source = prepare_core.prepare(cache)
    revision = prepare_core.REV[:8]
    work = cache / f'build-{ABI}-{revision}'
    generator = ['-G', 'Ninja'] if shutil.which('ninja') or os.name == 'nt' else []
    subprocess.run([
        'cmake', '-S', source, '-B', work, *generator,
        f'-DCMAKE_TOOLCHAIN_FILE={toolchain}', '-DCMAKE_BUILD_TYPE=Release',
        f'-DANDROID_ABI={ABI}', f'-DANDROID_PLATFORM=android-{API}',
        '-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON',
        f'-DGIT_HASH={revision}', f'-DGIT_VERSION={revision}',
    ], check=True)
    subprocess.run([
        'cmake', '--build', work, '--config', 'Release', '--target', 'swanstation_libretro',
        '--parallel', str(min(os.cpu_count() or 1, 8)),
    ], check=True)
    rc = achievements.prepare(cache)
    target = f'--target=aarch64-linux-android{API}'
    objects = achievements.compile_objects(compiler, target, rc, work)
    subprocess.run([
        compiler, target, '-std=c++17', '-O2', '-DNDEBUG',
        '-shared', '-fPIC', '-static-libstdc++', '-fno-rtti', '-fno-exceptions',
        '-fvisibility=hidden', '-Wl,-z,max-page-size=16384', '-Wl,--no-undefined',
        '-Wl,-soname,libmistfall.so', '-Wl,--exclude-libs,ALL',
        '-I', source / 'dep/libretro-common/include',
        '-I', rc / 'include', *achievements.FLAGS, *objects, HERE / 'achievements.cpp',
        HERE / 'bridge.cpp', HERE / 'player.cpp', HERE / 'video.cpp',
        '-L', work, '-lswancore', '-landroid', '-lEGL', '-lGLESv3', '-llog', '-ldl',
        '-o', work / 'libmistfall.so',
    ], check=True)

    libs = stage / 'lib' / ABI
    assets = stage / 'assets'
    libs.mkdir(parents=True, exist_ok=True)
    assets.mkdir(parents=True, exist_ok=True)
    for name in ('libswancore.so', 'libmistfall.so'):
        subprocess.run([strip, '--strip-unneeded', work / name, '-o', libs / name], check=True)
    (assets / 'ThirdParty.txt').write_bytes(notices(source, rc).encode('utf-8'))
