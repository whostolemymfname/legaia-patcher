"""Fetch and verify the exact upstream SwanStation source used in this preview."""
import hashlib
import shutil
import sys
import tarfile
import urllib.request
from pathlib import Path

REV = "da9ec3dfb4a286a55344b85914b94a56d5b501dd"
SHA = "ea275dd699ddc1be6f128871fea99b241ce3543133b3aaaca92661b92bbe3caa"
URL = f"https://codeload.github.com/libretro/swanstation/tar.gz/{REV}"


def prepare(cache):
    cache = Path(cache).resolve()
    cache.mkdir(parents=True, exist_ok=True)
    archive = cache / 'swan.tar.gz'
    if not archive.exists():
        urllib.request.urlretrieve(URL, archive)
    if hashlib.sha256(archive.read_bytes()).hexdigest() != SHA:
        raise ValueError("Wrong source archive. See android/README.md.")
    root = cache / ('swanstation-' + REV)
    if root.exists():
        shutil.rmtree(root)
    with tarfile.open(archive) as src:
        src.extractall(cache, filter='data')
    # Mistfall changes, 2026-12-26. No emulation or game code changes.
    # Expose the disc identifier already decoded by the core before using US offsets.
    with (root/'src/libretro/libretro_host_interface.c').open('a') as f:
        f.write('\n/* Mistfall: expose the detected serial to the local player. */\n'
                'RETRO_API const char *mistfall_disc_id(void) { return g_running_game.code; }\n')
    with (root/'src/libretro/CMakeLists.txt').open('a') as f:
        f.write('\nset_target_properties(swanstation_libretro PROPERTIES OUTPUT_NAME "libswancore")\n')
    return root


if __name__ == "__main__":
    print(prepare(sys.argv[1]))
