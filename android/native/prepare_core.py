"""Fetch and verify the exact upstream SwanStation source used in this preview."""
import hashlib
import shutil
import sys
import tarfile
import urllib.request
if __package__:
    from . import patch_indexed_gl
else:
    import patch_indexed_gl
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
    # Mistfall changes, 2026-12-26. Read-only status hooks and OpenGL scale switching.
    here = Path(__file__).resolve().parent
    dest = root/'src/libretro'
    shutil.copyfile(here/'mistfall_video.h', dest/'mistfall_video.h')
    with (dest/'libretro_host_interface.c').open('a', encoding='utf-8') as f:
        f.write('\n' + (here/'core_report.inc').read_text(encoding='utf-8'))
    with (root/'src/libretro/CMakeLists.txt').open('a') as f:
        f.write('\nset_target_properties(swanstation_libretro PROPERTIES OUTPUT_NAME "libswancore")\n')
    # The core updates its nominal scale before copying out the old VRAM.
    # Decode the old texture with its own dimensions during a live scale change.
    gl = root/'src/core/gpu_hw_opengl.c'
    code = gl.read_text(encoding='utf-8')
    before = 'uniforms.resolution_scale = g_gpu_hw.resolution_scale;\n   uniforms.average'
    after = ('/* Mistfall: read the scale of the still-bound VRAM texture. */\n'
             '   uniforms.resolution_scale = s_gl.vram.width / VRAM_WIDTH;\n   uniforms.average')
    if code.count(before) != 1:
        raise ValueError("Unexpected SwanStation OpenGL readback implementation")
    code = code.replace(before, after)
    # Observe actual PS1 transfers, including writes which a renderer cannot
    # replace. Never treat a resolution-change reupload as a game texture.
    for name in ('mistfall_textures.h', 'mistfall_textures.inc', 'mistfall_indexed.inc', 'mistfall_portrait.inc'):
        shutil.copyfile(here/name, gl.parent/name)
    def once(text, old, new):
        if text.count(old) != 1:
            raise ValueError("Unexpected SwanStation GPU source near " + old[:50])
        return text.replace(old, new)
    gpu = gl.parent/'gpu.c'
    commands = gpu.read_text(encoding='utf-8')
    begin = 'static void finish_vram_write(void)\n{'
    end = 'static void draw_primitive(uint32_t rc)\n{'
    first, last = commands.index(begin), commands.index(end)
    writes = commands[first:last]
    if writes.count('g_gpu.renderer->update_vram(') != 3:
        raise ValueError("Unexpected SwanStation VRAM upload commands")
    commands = (commands[:first] + '#include "mistfall_textures.inc"\n\n' +
                writes.replace('g_gpu.renderer->update_vram(', 'mistfall_submit(') + commands[last:])
    commands = once(commands, end, end + '\n   mistfall_draw(rc);')
    copy = '            copy_vram(source, destination, width, height);'
    commands = once(commands, copy, '            if (mistfall_scan.stats.recording)\n'
                    '               mistfall_increment(&mistfall_scan.stats.copies);\n' + copy)
    commands = once(commands, copy, '            mf_copy(source,destination,width,height);\n' + copy)
    fill = '                  g_gpu.renderer->fill_vram(position, GPU_XY(width, height), word & 0x00FFFFFFu);'
    commands = once(commands, fill, '               {\n'
                    '                  mf_write(GPU_XY_W(position), GPU_XY_H(position), width, height, NULL, false);\n'
                    + fill + '\n               }')
    gpu.write_text(commands, encoding='utf-8')
    include = '#include "texture_replacements.h"'
    code = once(code, include, include + '\n#include "mistfall_textures.h"')
    draw = '      draw_replacement(replacement, position, size);'
    code = once(code, draw, """   {
      if (data != g_vram)
         mistfall_textures_match(replacement->hash, GPU_XY_W(size), GPU_XY_H(size));
      draw_replacement(replacement, position, size);
   }""")
    gl.write_text(code, encoding='utf-8')
    # A SurfaceView should not expose the window behind SwanStation's borders.
    display = root/'src/core/host_display_opengl.c'
    code = display.read_text(encoding='utf-8')
    before = 'glClearColor(0.0f, 0.0f, 0.0f, 0.0f);'
    if code.count(before) != 1:
        raise ValueError("Unexpected SwanStation display clear")
    display.write_text(code.replace(before, 'glClearColor(0.0f, 0.0f, 0.0f, 1.0f); /* Mistfall: opaque border */'),
                       encoding='utf-8')
    patch_indexed_gl.apply(here, gl.parent)
    return root


if __name__ == "__main__":
    print(prepare(sys.argv[1]))
