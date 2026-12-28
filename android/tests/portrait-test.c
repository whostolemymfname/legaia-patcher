/* Run from the repository root:
 * cc -std=c11 -Wall -Wextra -Werror -fsanitize=address,undefined \
 *   android/tests/portrait-test.c -o /tmp/mistfall-portrait && /tmp/mistfall-portrait
 * Synthetic GP0 packets only. No game, Android SDK or GPU required. */
#include <assert.h>
#include <stdio.h>
#include <string.h>
#include "../native/mistfall_textures.h"

/* SwanStation gpu_types.h conventions, after the core has checked packet size. */
#define RETRO_API
#define GPU_RC_RAW_TEXTURE (1u<<24)
#define GPU_RC_TRANSPARENT (1u<<25)
#define GPU_RC_TEXTURED (1u<<26)
#define GPU_RC_QUAD (1u<<27)
#define GPU_RC_SHADED (1u<<28)
#define GPU_RC_PRIMITIVE(x) ((x)>>29)
#define GPU_PRIMITIVE_POLYGON 1u
#define GPU_DRAW_MODE_TEXTURE_MODE(x) (((x)>>7)&3u)
#define GPU_DRAW_MODE_TEXTURE_DISABLE (1u<<11)
#define GPU_DRAW_MODE_TEXTURE_PAGE_MASK 31u
#define GPU_PALETTE_X(p) (((p)&63u)*16u)
#define GPU_PALETTE_Y(p) (((p)>>6)&511u)
static struct { struct { unsigned mode,palette; } draw_mode; int drawing_offset_x,drawing_offset_y; } g_gpu;
static struct { unsigned gpu_pgxp_enable; } g_settings;
static struct { unsigned frame_number; } g_system;
static struct { uint16_t ram[512][1024]; uint8_t valid[512][1024]; } mirror,*mf=&mirror;
static uint32_t packet[12];
static unsigned length;
#define GPU_FIFO_PEEK(i) (assert((i)<length),packet[i])
#define FIFO_PEEK(fifo,i) (((uint64_t)(0x80001200u+4*(i))<<32) | GPU_FIFO_PEEK(i))
static int lookups,precision;
static float source_x[12],source_y[12];
static int pgxp_get_precise_vertex(uint32_t address,uint32_t value,int x,int y,float *px,float *py,float *w)
{
    unsigned i=(address-0x80001200u)/4;
    assert(i<length && packet[i]==value);
    assert(x==(int16_t)value+g_gpu.drawing_offset_x && y==(int16_t)(value>>16)+g_gpu.drawing_offset_y);
    ++lookups;
    *px=(float)x; *py=(float)y; *w=1;
    if (precision==1 && x-g_gpu.drawing_offset_x==32) *px+=0.375f;
    if (precision==2) *py+=1000; /* Stale match. */
    if (precision==3) {
        *px=source_x[i]+g_gpu.drawing_offset_x;
        *py=source_y[i]+g_gpu.drawing_offset_y;
    }
    return 0; /* Valid XY can lack a depth value. */
}
#include "../native/mistfall_portrait.inc"

enum { SIZE=MIST_FACE_SIZE*MIST_FACE_SIZE };
static uint32_t pixels[SIZE],flags;

static void select_slot(unsigned slot)
{
    g_gpu.draw_mode.mode=21+slot;
    g_gpu.draw_mode.palette=((484+slot)<<6)|1u;
    /* u=2 v=3 uses nibble 2 from one 4-bit texture word and CLUT index 5. */
    unsigned tx=(5+slot)*64;
    mirror.ram[259][tx]=0x0500;
    mirror.valid[259][tx]=1;
    mirror.ram[484+slot][21]=slot ? 0x7c00 : 0x001f;
    mirror.valid[484+slot][21]=1;
}

/* Eight strips crossing the origin test signed vertex decoding. */
static void strips(unsigned count,unsigned command)
{
    for (unsigned i=0; i<count; ++i) {
        packet[0]=command;
        length=1;
        for (unsigned j=0; j<((command&GPU_RC_QUAD)?4u:3u); ++j) {
            if (j && (command&GPU_RC_SHADED)) packet[length++]=command&0xffffff;
            unsigned x=(i%8)*8+(j&1)*8-32, y=(j>>1)*64-32;
            packet[length++]=(x&0xffff)|(y<<16);
            packet[length++]=0x0302;
        }
        mf_portrait_draw(packet[0]);
    }
}

static int read_pose(unsigned slot)
{
    ++g_system.frame_number;
    return mistfall_portrait(slot,pixels,SIZE,&flags);
}

/* A rigid strip array moving by a fraction of a game pixel. The PS1
 * rounds different edges at different times. PGXP tracks the true XY. */
static void rigid(float offset)
{
    for (int i=0;i<8;i++) {
        packet[0]=0x2d000000; length=1;
        for (int j=0;j<4;j++) {
            float x=50.25f+(i+(j&1))*5.4375f+offset, y=(j>>1)*50+60.25f;
            source_x[length]=x; source_y[length]=y;
            packet[length++]=(unsigned)x|((unsigned)y<<16);
            packet[length++]=0x0302;
        }
        mf_portrait_draw(packet[0]);
    }
}

int main(void)
{
    const uint32_t quad=0x2d000000, shaded=0x34808080;
    select_slot(0);
    strips(8,quad);
    mistfall_portrait_watch(1);
    assert(!read_pose(0)); /* Nothing accumulated while disarmed. */

    strips(8,quad|GPU_RC_TRANSPARENT);
    strips(8,quad&~GPU_RC_TEXTURED);
    g_gpu.draw_mode.mode=22;
    strips(8,quad);
    g_gpu.draw_mode.mode=21|128;
    strips(8,quad);
    g_gpu.draw_mode.mode=21;
    g_gpu.draw_mode.palette=483<<6;
    strips(8,quad);
    g_gpu.draw_mode.palette=(484<<6)|15;
    strips(8,quad);
    select_slot(1);
    strips(8,quad);
    assert(!read_pose(0) && !read_pose(1));

    select_slot(0);
    strips(7,quad);
    assert(!read_pose(0));
    strips(1,quad);
    assert(!read_pose(0)); /* No joining consecutive partial frames. */
    strips(8,quad);
    mistfall_portrait_watch(0);
    mistfall_portrait_watch(1);
    assert(!read_pose(0)); /* Pending poses cleared between encounters. */

    mirror.valid[259][320]=0;
    strips(8,quad);
    assert(!read_pose(0));
    mirror.valid[259][320]=1;
    mirror.valid[484][21]=0;
    strips(8,quad);
    assert(!read_pose(0));
    mirror.valid[484][21]=1;
    mirror.ram[484][21]=0;
    strips(8,quad);
    assert(!read_pose(0)); /* Transparent palette entry. */
    select_slot(0);
    strips(MF_FACE_LIMIT+1,quad);
    assert(!read_pose(0)); /* Never rasterize truncated geometry. */

    mistfall_portrait_watch(0x81);
    strips(8,quad);
    assert(!mistfall_portrait(0,pixels,SIZE,&flags)); /* Still submitting this frame. */
    select_slot(7);
    strips(8,shaded);
    ++g_system.frame_number;
    assert(!mistfall_portrait(8,pixels,SIZE,&flags));
    assert(!mistfall_portrait(0,NULL,SIZE,&flags));
    assert(!mistfall_portrait(0,pixels,SIZE-1,&flags));
    assert(mistfall_portrait(0,pixels,SIZE,&flags));
    assert(!pixels[0] && !pixels[SIZE-1]);
    assert(pixels[64*128+64]==0xffff0000);
    assert(!mistfall_portrait(0,pixels,SIZE,&flags));
    assert(mistfall_portrait(7,pixels,SIZE,&flags));
    assert(pixels[15*128+10]==0xff0000ff);
    assert(!pixels[112*128+14]); /* Triangles cover only half of each strip. */
    strips(8,quad);
    assert(!read_pose(7)); /* Success disarms this slot. */
    /* Command-phase polls repeatedly rearm the same slot. Each thumbnail
     * must represent the newly submitted packets, never the frozen pose. */
    for (unsigned i=0;i<6;++i) {
        mistfall_portrait_watch(1u<<7);
        assert(!read_pose(7));
        strips(8,i%2 ? shaded : quad);
        assert(read_pose(7)==64*256);
        assert((pixels[112*128+14]!=0)==(i%2==0));
    }
    mistfall_portrait_watch(1u<<7);
    strips(8,quad);
    for (unsigned i=0;i<8;++i)
        for (unsigned j=0;j<4;++j) mf_poses[7].polys[i].vertex[j].x*=2;
    assert(read_pose(7)==128*256); /* Both normalize to a 128px tile. */
    assert(!mf_wanted && !flags && !lookups);

    g_gpu.drawing_offset_x=19; g_gpu.drawing_offset_y=-43;
    g_settings.gpu_pgxp_enable=1;
    for (precision=0;precision<=2;precision++) {
        mistfall_portrait_watch(1u<<7);
        strips(8,quad);
        assert(read_pose(7)==64*256+(precision==1?96:0));
        assert(lookups==(precision+1)*32);
        assert(flags==(precision==1?MIST_POSE_PGXP|MIST_POSE_SUBPIXEL:MIST_POSE_PGXP));
    }
    uint32_t baseline[SIZE];
    for (int enabled=0;enabled<=1;enabled++) {
        g_settings.gpu_pgxp_enable=enabled;
        mistfall_portrait_watch(1u<<7); rigid(0);
        assert(read_pose(7)==50*256);
        memcpy(baseline,pixels,sizeof(pixels));
        mistfall_portrait_watch(1u<<7); rigid(0.625f);
        assert(read_pose(7)==50*256);
        assert((memcmp(baseline,pixels,sizeof(pixels))==0)==enabled);
        assert(flags==(enabled?MIST_POSE_PGXP|MIST_POSE_SUBPIXEL:0));
    }
    assert(!read_pose(7) && !flags);
    puts("Portrait pass OK: capture, PGXP address and offsets, fractional XY without depth, fallback and rigid translation.");
    return 0;
}
