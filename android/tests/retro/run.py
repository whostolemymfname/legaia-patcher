"""Offline Linux JNI check. Needs JDK 17+, C/C++, pycdlib and chdman.

python3 android/tests/retro/run.py <rcheevos source> <desktop libswancore.so directory> [jni.h]

Use the unpacked rcheevos revision from the Android build cache and the desktop
core built for tests/boot. No Android runtime, disc dump, or account is used.
"""
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile

HERE = Path(__file__).resolve().parent
NATIVE = HERE.parents[1] / 'native'
sys.path.insert(0, str(NATIVE))
import achievements


def test(rc: Path, core: Path, jni: Path, work: Path):
    def run(*command):
        subprocess.run(command, cwd=work, check=True)

    run(sys.executable, HERE.parent/'boot/disc.py', work)
    run('chdman', 'createcd', '-i', 'raw.cue', '-o', 'probe.chd')
    exe = work/'TEST_123.45'
    expected = hashlib.md5(exe.name.encode() + exe.read_bytes(), usedforsecurity=False).hexdigest()

    # Keep NDK libc headers out of the host compiler's include search path.
    shutil.copyfile(jni, work/'jni.h')
    platform = jni.parent/'linux/jni_md.h'
    if platform.is_file():
        shutil.copyfile(platform, work/'jni_md.h')
    flags = ['-fPIC', '-O2', '-DNDEBUG', '-I', rc/'include', *achievements.FLAGS]
    run('cc', '-std=gnu11', *flags, '-c', *achievements.sources(rc))
    run('c++', '-std=c++17', *flags, '-shared', '-fno-rtti', '-fno-exceptions',
        '-Wl,--no-undefined', '-I.', '-I', NATIVE,
        NATIVE/'achievements.cpp', HERE/'ram.cpp', *work.glob('*.o'),
        '-L', core, '-lswancore', '-Wl,-rpath,'+str(core), '-pthread', '-o', 'libretrotest.so')
    run('java', '-m', 'jdk.compiler/com.sun.tools.javac.Main', '-encoding', 'UTF-8',
        '-d', work, HERE/'Retro.java')
    run('java', '-Xcheck:jni', '-Djava.library.path=.', '-cp', work,
        'com.mistfall.legaia.Retro', work/'probe.chd', expected)


if __name__ == '__main__':
    if len(sys.argv) not in (3, 4):
        sys.exit(__doc__)
    home = Path(os.environ.get('JAVA_HOME') or Path(shutil.which('java')).resolve().parents[1])
    header = Path(sys.argv[3]).resolve() if len(sys.argv) == 4 else home/'include/jni.h'
    with tempfile.TemporaryDirectory() as tmp:
        test(Path(sys.argv[1]).resolve(), Path(sys.argv[2]).resolve(), header, Path(tmp))
