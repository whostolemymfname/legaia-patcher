/* Host integration check against the pinned SwanStation PGXP implementation.
 * Run after preparing the core. See android/README.md. No game data required. */
#include <assert.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include "pgxp.h"
#include "settings.h"
#include "gpu.h"
#include "common/log.h"
#include "../native/mistfall_textures.h"

Settings g_settings;
gpu_state_t g_gpu;
uint32_t g_ram_mask=0x1fffffu;
void Log_Write(const char *channel,const char *func,enum LogLevel level,const char *message)
{
    (void)channel; (void)func; (void)level;
    fprintf(stderr,"%s\n",message);
    abort();
}
static struct { unsigned frame_number; } g_system;
static struct { uint16_t ram[512][1024]; uint8_t valid[512][1024]; } mirror,*mf=&mirror;
#include "../native/mistfall_portrait.inc"

enum { SIZE=MIST_FACE_SIZE*MIST_FACE_SIZE };
static uint32_t pixels[SIZE],first[SIZE];

/* Each quad travels through the GTE registers, memory tracking and GPU FIFO.
 * A rigid shape should render identically through fractional camera steps. */
static void submit(float offset,int store)
{
    mistfall_portrait_watch(1);
    const uint32_t command=0x2d000000;
    for (int i=0;i<8;i++) {
        FIFO_CLEAR(g_gpu.fifo);
        FIFO_PUSH(g_gpu.fifo,command);
        for (int j=0;j<4;j++) {
            float x=50.25f+(i+(j&1))*5.4375f+offset,y=(j>>1)*50+60.25f;
            uint32_t value=(unsigned)x|((unsigned)y<<16);
            uint32_t address=0x80012000u+16*i+4*j;
            if (store) {
                pgxp_gte_push_vertex(x,y,1024,value);
                pgxp_cpu_swc2(14u<<16,value,address);
            }
            FIFO_PUSH(g_gpu.fifo,((uint64_t)address<<32)|value);
            FIFO_PUSH(g_gpu.fifo,0x0302);
        }
        mf_portrait_draw(command);
        assert(FIFO_SIZE(g_gpu.fifo)==9);
    }
    ++g_system.frame_number;
}

int main(void)
{
    uint32_t flags;
    g_gpu.draw_mode.mode=21;
    g_gpu.draw_mode.palette=(484<<6)|1u;
    g_gpu.drawing_offset_x=-15;
    g_gpu.drawing_offset_y=12;
    mirror.ram[259][320]=0x0500; mirror.valid[259][320]=1;
    mirror.ram[484][21]=0x001f; mirror.valid[484][21]=1;
    g_settings.gpu_pgxp_enable=1;
    g_settings.gpu_pgxp_tolerance=1.0f;
    pgxp_initialize();
    submit(0,0);
    assert(mistfall_portrait(0,pixels,SIZE,&flags)==50*256 && flags==MIST_POSE_PGXP);
    for (int i=0;i<64;i++) {
        submit(i/64.f,1);
        assert(mistfall_portrait(0,pixels,SIZE,&flags)==50*256);
        assert(flags==(MIST_POSE_PGXP|MIST_POSE_SUBPIXEL));
        if (!i) memcpy(first,pixels,sizeof(first));
        else assert(memcmp(first,pixels,sizeof(first))==0);
    }
    pgxp_shutdown();
    puts("PASS SwanStation PGXP lookup, missing data, drawing offsets and 64 subpixel camera positions.");
    return 0;
}
