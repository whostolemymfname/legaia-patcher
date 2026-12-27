"""Standalone PS1 test, assembled and authored here. No external console data."""
from pathlib import Path
import io, struct, pycdlib
import sys
root=Path(sys.argv[1])
root.mkdir(exist_ok=True,parents=True)
code = [0x3c0bbf80]  # lui t3,0xbf80 (uncached device registers)

def gpu(port, *words):
    for word in words:
        # lui t4,hi ; ori t4,t4,lo ; sw t4,port(t3)
        code.extend([0x3c0c0000 | (word >> 16), 0x358c0000 | (word & 0xffff), 0xad6c0000 | port])

# Generate a real 320x240 NTSC frame with an untextured triangle. This leaves a
# known picture for measuring VRAM resolution after the boot screens disappear.
gpu(0x1814, 0, 0x08000001, 0x05000000, 0x06c60260, 0x07042018, 0x03000000)
gpu(0x1810, 0xe1000400, 0xe3000000, 0xe403bd3f, 0xe5000000)
picture = (0x02201008, 0, 0x00f00140,
           0x20ffe888, 0x00200020, 0x00d00020, 0x00200120)
if '--indexed' in sys.argv[2:]:
    # Page at (512,0), two palettes at (640,0) and (640,1). Two adjacent
    # quads use identical index data. Only their palettes differ.
    depth=int(sys.argv[sys.argv.index('--indexed')+1])
    assert depth in (4,8)
    mode=0x08 if depth==4 else 0x88
    palette=(0x001f0000, *([0x7c007c00]*((1<<(depth-1))-1)),
             0x7c000000, *([0x001f001f]*((1<<(depth-1))-1)))
    texels=0x11111111 if depth==4 else 0x01010101
    def indexed_quad(x,clut):
        return (0x2d808080, 0x00780000+x, clut<<16, 0x00780008+x, (mode<<16)|8,
                0x00800000+x, 0x00000800, 0x00800008+x, 0x00000808)
    picture+=(0xa0000000, 0x00000280, 0x00020000|(1<<depth), *palette,
              0xa0000000, 0x00000200, 0x00080008, *([texels]*32), 0xe1000400|mode,
              *indexed_quad(160,0x28), *indexed_quad(172,0x68))
    if '--auto' in sys.argv[2:]:
        # Redraw from resident VRAM without new uploads. Only the two
        # original quads qualify until the test requests the crowded view.
        idle=(0xe1000400|mode, *indexed_quad(160,0x28), *indexed_quad(172,0x68))
        crowded=idle
        if depth==4:
            for row in range(2,28):
                picture+=(0xa0000000, 0x280|(row<<16), 0x00010010,
                          row<<21, *([0]*7))
                if row<26:
                    q=indexed_quad(4+6*row,0x28+64*row)
                    # Use the last polygon half as often, so the popular
                    # palettes win the initial 24 slots deterministically.
                    if row==25:
                        cold=q
                        crowded+=q
                    else:
                        crowded+=q+q
            # Two additional palettes only used by a sprite and an effect.
            transparent=indexed_quad(8,0x28+64*26)
            idle+=(transparent[0]|0x02000000, *transparent[1:],
                   0x65808080, 0x00780018, (0x28+64*27)<<16, 0x00080008)
    if '--rim' in sys.argv[2:]:
        # Exercise a 24-page pack without game data. Add distinct green
        # palettes to the left of the two quads used for pixel readback.
        assert depth==4
        for row in range(2,24):
            picture+=(0xa0000000, 0x280|(row<<16), 0x00010010,
                      row<<21, *([0]*7), *indexed_quad(4+6*row,0x28+64*row))
if '--textures' in sys.argv[2:]:
    # Each redraw uploads an 8x8 red direct-color texture and uses it on a
    # quad centered near (160,120). The desktop test replaces just this upload.
    quad = (0xe1000508, 0x2d808080, 0x007800a0, 0, 0x007800a8, 0x01080008,
            0x008000a0, 0x00000800, 0x008000a8, 0x00000808)
    picture += (0xa0000000, 0x00000200, 0x00080008, *([0x001f001f]*32), *quad)
gpu(0x1810, *picture)

code += [
    0x3c088002, # lui t0,0x8002
    0x3c095453, # lui t1,0x5453
    0x3529494d, # ori t1,t1,0x494d
    0xad090000, # sw t1,0(t0)
    0x3c094c4c, # lui t1,0x4c4c
    0x35294146, # ori t1,t1,0x4146
    0xad090004, # sw t1,4(t0)
    0x240a0000, # addiu t2,zero,0
    0xad000020, # sw zero,32(t0)  - GP1 display command mailbox
]
loop = len(code)
code += [
    0x254a0001, # loop: addiu t2,t2,1
    0xad0a0008, # sw t2,8(t0)
    0x8d0d0020, # lw t5,32(t0)
    0x00000000, # load delay
    0x11a0fffb, # beq t5,zero,loop
    0x00000000, # nop
    0xad6d1814, # sw t5,0x1814(t3) - change display depth
    0xad000020, # sw zero,32(t0) - acknowledge
]
if '--auto' in sys.argv[2:]:
    code += [0x8d0e0024, 0]  # lw t6,36(t0); nop
    views=[(1,idle),(2,crowded)]
    if depth==4:
        views.append((3,cold))
    for selector, commands in views:
        code += [0x240f0000 | selector, 0x15cf0000 | (3 * len(commands) + 3), 0]
        gpu(0x1810, *commands)
        code += [0x10000000 | ((loop - len(code) - 1) & 0xffff), 0]
# A live resolution change preserves old pixels. Redraw the geometry only on
# request so the tests can tell a genuine higher-resolution render from a zoom.
if '--textures' in sys.argv[2:]:
    # A second mailbox chooses a copy, a draw from a resident texture or a
    # masked upload. A zero selector leaves the regular redraw unchanged.
    code += [0x8d0e0024, 0]  # lw t6,36(t0); nop
    for selector, commands in [(1, (0x80000000, 0x00000200, 0x00000220, 0x00080008)), (2, quad)]:
        code += [0x240f0000 | selector,  # addiu t7,zero,selector
                 0x15cf0000 | (3 * len(commands) + 3), 0]  # bne t6,t7,skip; nop
        gpu(0x1810, *commands)
        code += [0x10000000 | ((loop - len(code) - 1) & 0xffff), 0]
    code += [0x240f0003, 0x15cf0004, 0]  # if selector == 3, check mask bits
    gpu(0x1810, 0xe6000002)
gpu(0x1810, *picture)
if '--textures' in sys.argv[2:]:
    gpu(0x1810, 0xe6000000)
code += [0x10000000 | ((loop - len(code) - 1) & 0xffff), 0]  # beq zero,zero,loop; nop
payload=((len(code)+511)//512)*2048
exe=bytearray(2048+payload)
exe[0:8]=b'PS-X EXE'
struct.pack_into('<4I',exe,0x10,0x80010000,0,0x80010000,payload)
struct.pack_into('<I',exe,0x30,0x801ffff0)
notice=b'Mistfall boot fixture - no gameplay - North America'
exe[0x4c:0x4c+len(notice)]=notice
struct.pack_into('<%dI'%len(code),exe,2048,*code)
boot=b'BOOT = cdrom:\\TEST_123.45;1\r\nTCB = 4\r\nEVENT = 10\r\nSTACK = 801FFFF0\r\n'
disc=pycdlib.PyCdlib()
disc.new(interchange_level=1,sys_ident="PLAYSTATION",vol_ident="MISTFALL_TEST",app_ident_str="PLAYSTATION",xa=True)
for name,blob in [('SYSTEM.CNF',boot),('TEST_123.45',exe)]:
    (root/name).write_bytes(blob)
    disc.add_fp(io.BytesIO(blob),len(blob),iso_path='/'+name+';1')
disc.write(str(root/'probe.iso'))
disc.close()
with (root/'probe.iso').open('ab') as f:
    f.truncate(max(450*2048,f.tell()))
(root/'probe.cue').write_text('FILE "probe.iso" BINARY\n  TRACK 01 MODE1/2048\n    INDEX 01 00:00:00\n')
# Raw Mode 2 Form 1 sector header, EDC, and two CD-ROM error correction passes.
def bcd(n): return ((n//10)<<4)|(n%10)
edc=[0]*256
fwd=[0]*256
back=[0]*256
for n in range(256):
    a=n
    for _ in range(8):
        a=(a>>1)^(0xd8018001 if a&1 else 0)
    edc[n]=a
    fwd[n]=(n<<1)^(0x11d if n&128 else 0)
    back[n^fwd[n]]=n

def parity(data,rows,cols,mult,inc):
    assert len(data)==rows*cols
    result=bytearray(rows*2)
    for row in range(rows):
        idx=(row//2)*mult + (row&1)
        a=b=0
        for col in range(cols):
            v=data[idx]
            idx=(idx+inc)%len(data)
            b^=v
            a=fwd[a^v]
        a=back[fwd[a]^b]
        result[row]=a
        result[row+rows]=a^b
    return result

with (root/'probe.iso').open('rb') as iso,(root/'raw.bin').open('wb') as raw:
    frame=150
    while (data:=iso.read(2048)):
        m,rem=divmod(frame,4500)
        s,f=divmod(rem,75)
        sector=bytearray(b'\x00'+b'\xff'*10+b'\x00'+bytes(4)+bytes([0,0,8,0])*2+data)
        check=0
        for n in sector[16:]:
            check=(check>>8)^edc[(check^n)&255]
        sector.extend(struct.pack('<I',check))
        sector.extend(parity(sector[12:],86,24,2,86))
        sector.extend(parity(sector[12:],52,43,86,88))
        sector[12:16]=bytes([bcd(m),bcd(s),bcd(f),2])
        assert len(sector)==2352
        raw.write(sector)
        frame+=1
(root/'raw.cue').write_text('FILE "raw.bin" BINARY\n  TRACK 01 MODE2/2352\n    INDEX 01 00:00:00\n')
