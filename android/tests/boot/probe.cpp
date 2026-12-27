// Real SwanStation and GLES, offscreen surfaces in place of Android windows.
#include <EGL/egl.h>
static unsigned swaps;
static EGLBoolean countSwap(EGLDisplay display,EGLSurface surface) {
    ++swaps;
    return eglSwapBuffers(display,surface);
}
#define eglSwapBuffers countSwap
#include "shim.h"
#undef eglSwapBuffers
#include "player.h"
#include <array>
#include <cstring>

static bool containsImage(bool triangle=false) {
    GLint prior;
    glGetIntegerv(GL_READ_FRAMEBUFFER_BINDING, &prior);
    glBindFramebuffer(GL_READ_FRAMEBUFFER, 0);
    std::vector<uint32_t> frame(288*128);
    glReadPixels(128,264,288,128,GL_RGBA,GL_UNSIGNED_BYTE,frame.data());
    glBindFramebuffer(GL_READ_FRAMEBUFFER, prior);
    if (triangle) {
        // Both the bright polygon and the dark background must survive VRAM migration.
        const auto* pixels=reinterpret_cast<const unsigned char*>(frame.data());
        bool bright=false, dark=false;
        for (size_t i=0;i<frame.size();++i) {
            bright |= pixels[4*i+1]>180;
            dark |= pixels[4*i+1]<80;
        }
        return bright && dark;
    }
    return *std::max_element(frame.begin(),frame.end()) != *std::min_element(frame.begin(),frame.end());
}

// The 320x240 test picture has 224 active lines with the default overscan crop.
// Test the source view in SwanStation, independently of the presentation buffer.
static void checkView(unsigned scale, bool gpu, bool pgxp, bool smooth) {
    const auto v=player::videoInfo();
    printf("Rasterizer %s %ux, active %ux%u -> %ux%u, PGXP %u, smooth %u\n",
           v.gpu?"GPU":"software",v.scale,v.baseWidth,v.baseHeight,v.width,v.height,v.pgxp,v.smooth);
    assert(v.gpu==gpu && v.scale==scale && v.pgxp==pgxp && v.smooth==smooth);
    assert(!v.rgb24 && !v.downsample && v.baseWidth==320 && v.baseHeight==224);
    assert(v.width==320*scale && v.height==224*scale);
    assert(containsImage(true));
    assert(!video::failed());
    assert(glGetError()==GL_NO_ERROR);
}

int main(int argc, char** argv) {
    assert(argc==3);
    ANativeWindow wide{800,450}, tall{480,720};
    std::array<int16_t,32768> pcm{};
    for (int scale : {1,2,3,5}) {
        int samples=0, images=0, tick=0;
        assert(video::open(&wide));
        assert(player::boot(argv[1],argv[2],argv[2],scale));
        assert(player::ram() && player::card());
        assert(!strcmp(player::serial(), "TEST-12345"));
        for (; tick<900; tick++) {
            int n=player::run(0,pcm.data(),pcm.size());
            assert(n>=0 && n<=int(pcm.size()));
            samples+=n;
            if (tick%10==9 && containsImage()) ++images;
            assert(!video::failed() && glGetError()==GL_NO_ERROR);
            if (!memcmp(player::ram()+0x20000,"MISTFALL",8)) break;
            if (tick==63) {
                assert(video::attach(nullptr));
                assert(video::attach(&tall));
            }
        }
        assert(tick<900 && samples>0 && images>5);
        auto step=[&](bool present=true) {
            const unsigned before=swaps;
            const int n=player::run(0,pcm.data(),pcm.size(),present);
            assert(n>=0 && n<=int(pcm.size()));
            assert(swaps==before+unsigned(present));
            assert(!memcmp(player::ram()+0x20000,"MISTFALL",8));
        };
        step();
        checkView(scale,scale>1,scale>=3,false);
        // The test program consumes GP1 display commands from this mailbox.
        // 24-bit scanout must return to native dimensions without losing GPU scale.
        memcpy(player::ram()+0x20020,"\x11\x00\x00\x08",4);
        step(); step();
        const auto movie=player::videoInfo();
        printf("24-bit view %ux%u at %ux internal scale\n",movie.width,movie.height,movie.scale);
        assert(movie.rgb24 && movie.scale==unsigned(scale));
        assert(movie.width==320 && movie.height==224);
        memcpy(player::ram()+0x20020,"\x01\x00\x00\x08",4);
        step(); step();
        checkView(scale,scale>1,scale>=3,false);
        assert(!player::setScale(4));
        if (scale>1) {
            if (scale==2) {
                assert(player::setScale(5));
                step(); step();
                checkView(5,true,false,false);
            }
            assert(player::setScale(1));
            step(); step();
            checkView(1,true,scale>=3,false);
            assert(player::setScale(scale) && player::setFilter(true));
            step(); step();
            checkView(scale,true,scale>=3,true);
            assert(player::setFilter(false));
            step(); step();
        } else {
            assert(!player::setScale(3) && !player::setFilter(true));
        }
        // Intermediate fast-forward frames still execute the PS1 program.
        uint8_t counter[4];
        memcpy(counter,player::ram()+0x20008,4);
        step(false); step(false);
        assert(memcmp(counter,player::ram()+0x20008,4));
        step();
        checkView(scale,scale>1,scale>=3,false);
        // Exercise the real patch parser on two unused words in the test program.
        player::patches("80020010 1357+D0020010 1357+80020012 2468");
        for (int i=0;i<3;i++) assert(player::run(0,pcm.data(),pcm.size())>=0);
        assert(!memcmp(player::ram()+0x20010,"\x57\x13\x68\x24",4));
        player::patches("");
        memset(player::ram()+0x20010,0,4);
        assert(player::run(0,pcm.data(),pcm.size())>=0);
        assert(!memcmp(player::ram()+0x20010,"\0\0\0\0",4));
        printf("PASS %dx, %s, marker at frame %d, %d audio samples, video controls, frame skip, patch set and clear\n",
               scale,player::serial(),tick+1,samples);
        player::stop();
        video::close();
    }
}
