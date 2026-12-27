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
static void checkView(unsigned scale, bool gpu, bool pgxp, unsigned texture) {
    const auto v=player::videoInfo();
    printf("Rasterizer %s %ux, active %ux%u -> %ux%u, PGXP %u, texture %u\n",
           v.gpu?"GPU":"software",v.scale,v.baseWidth,v.baseHeight,v.width,v.height,v.pgxp,v.smooth);
    assert(v.gpu==gpu && v.scale==scale && v.pgxp==pgxp && v.smooth==texture);
    assert(!v.rgb24 && !v.downsample && v.baseWidth==320 && v.baseHeight==224);
    assert(v.width==320*scale && v.height==224*scale);
    assert(containsImage(true));
    assert(!video::failed());
    assert(glGetError()==GL_NO_ERROR);
}

// Verify the actual Android-bound image, not just its intended size. The disc
// fills all four edges with a uniform dark blue and draws a bright triangle
// near the upper left. Every pixel outside the fitted view must be opaque black.
static unsigned checkOutput(ANativeWindow screen, int left, int bottom, int width, int height,
                            bool sharpLines=false) {
    assert(video::outputWidth()==unsigned(width) && video::outputHeight()==unsigned(height));
    GLint prior;
    glGetIntegerv(GL_READ_FRAMEBUFFER_BINDING,&prior);
    glBindFramebuffer(GL_READ_FRAMEBUFFER,0);
    std::vector<uint32_t> pixels(screen.width*screen.height);
    glReadPixels(0,0,screen.width,screen.height,GL_RGBA,GL_UNSIGNED_BYTE,pixels.data());
    glBindFramebuffer(GL_READ_FRAMEBUFFER,prior);
    const auto at=[&](int x,int y) { return pixels[y*screen.width+x]; };
    const auto background=at(left+width/2,bottom+height/10);
    assert(background!=0xff000000u && (background&0xff00u)<(80u<<8));
    const auto foreground=at(left+width/4,bottom+height*3/4);
    assert((foreground&0xff00u)>(180u<<8));
    unsigned blended=0;
    for (int y=0;y<screen.height;++y) {
        for (int x=0;x<screen.width;++x) {
            const auto p=at(x,y);
            const auto green=(p>>8)&0xff;
            if (green>=80 && green<=180) ++blended;
            assert((p>>24)==255);
            if (x<left || y<bottom || x>=left+width || y>=bottom+height)
                assert(p==0xff000000u);
            else if (x==left || y==bottom || x==left+width-1 || y==bottom+height-1)
                assert(p==background); // no sampling of unused texture rows or columns
            else if (sharpLines) {
                // Cross the straight sides of the triangle, well away from its corners.
                const int u=x-left, v=y-bottom;
                if ((u>width/5 && u<width*2/5 && v>height*2/3) ||
                    (v>height*2/5 && v<height*3/5 && u<width/5))
                    assert(p==background || p==foreground);
            }
        }
    }
    assert(!video::failed() && glGetError()==GL_NO_ERROR);
    return blended; // Midtones on this two-color image come from interpolation.
}

// Count distinct X positions along the triangle's slanted edge on the final
// surface. At 1920x1080 both 1x and 3x are enlarged, so the screen can show
// every step of the 176-scanline edge at both internal resolutions.
static unsigned edgeCount(ANativeWindow screen) {
    GLint prior;
    glGetIntegerv(GL_READ_FRAMEBUFFER_BINDING,&prior);
    glBindFramebuffer(GL_READ_FRAMEBUFFER,0);
    std::vector<uint32_t> pixels(screen.width*screen.height);
    glReadPixels(0,0,screen.width,screen.height,GL_RGBA,GL_UNSIGNED_BYTE,pixels.data());
    glBindFramebuffer(GL_READ_FRAMEBUFFER,prior);
    std::vector<bool> used(screen.width);
    for (int y=0;y<screen.height;++y) {
        for (int x=screen.width-1;x>=0;--x) {
            if ((pixels[y*screen.width+x]&0xff00u)>(180u<<8)) {
                used[x]=true;
                break;
            }
        }
    }
    return std::count(used.begin(),used.end(),true);
}

// Use sentinel GLES state unlike the usual core defaults so a leaked binding
// or a missed restore cannot hide behind the next core frame.
static void checkEdgeState() {
    ANativeWindow screen{160,96};
    assert(video::open(&screen));
    GLuint texture, sampler, array, buffer, fbo;
    glGenTextures(1,&texture); glGenSamplers(1,&sampler); glGenVertexArrays(1,&array);
    glGenBuffers(1,&buffer); glGenFramebuffers(1,&fbo);
    glBindVertexArray(array);
    glBindFramebuffer(GL_FRAMEBUFFER,fbo);
    glBindTexture(GL_TEXTURE_2D,texture);
    glBindSampler(0,sampler);
    glActiveTexture(GL_TEXTURE1);
    glBindTexture(GL_TEXTURE_2D,texture);
    glBindBuffer(GL_PIXEL_UNPACK_BUFFER,buffer);
    glPixelStorei(GL_UNPACK_ROW_LENGTH,200);
    glViewport(3,4,27,31);
    glColorMask(GL_FALSE,GL_TRUE,GL_FALSE,GL_TRUE);
    constexpr GLenum flags[] = {GL_SCISSOR_TEST, GL_BLEND, GL_DEPTH_TEST, GL_CULL_FACE,
                                GL_STENCIL_TEST, GL_RASTERIZER_DISCARD, GL_DITHER};
    for (GLenum cap : flags) glEnable(cap);
    video::pixel(RETRO_PIXEL_FORMAT_XRGB8888);
    video::setEdgeAA(true);
    std::vector<uint32_t> pixels(128*96,0x00552211);
    video::refresh(pixels.data(),128,96,128*4);
    assert(video::edgeAA() && !video::failed());
    auto binding=[](GLenum key) { GLint value; glGetIntegerv(key,&value); return GLuint(value); };
    assert(binding(GL_CURRENT_PROGRAM)==0 && binding(GL_VERTEX_ARRAY_BINDING)==array);
    assert(binding(GL_DRAW_FRAMEBUFFER_BINDING)==fbo && binding(GL_READ_FRAMEBUFFER_BINDING)==fbo);
    assert(binding(GL_ACTIVE_TEXTURE)==GL_TEXTURE1 && binding(GL_TEXTURE_BINDING_2D)==texture);
    glActiveTexture(GL_TEXTURE0);
    assert(binding(GL_TEXTURE_BINDING_2D)==texture && binding(GL_SAMPLER_BINDING)==sampler);
    assert(binding(GL_PIXEL_UNPACK_BUFFER_BINDING)==buffer && binding(GL_UNPACK_ROW_LENGTH)==200);
    for (GLenum cap : flags) assert(glIsEnabled(cap));
    GLint viewport[4];
    GLboolean mask[4];
    glGetIntegerv(GL_VIEWPORT,viewport); glGetBooleanv(GL_COLOR_WRITEMASK,mask);
    assert(viewport[0]==3 && viewport[1]==4 && viewport[2]==27 && viewport[3]==31);
    assert(!mask[0] && mask[1] && !mask[2] && mask[3]);
    glBindFramebuffer(GL_READ_FRAMEBUFFER,0);
    glReadPixels(0,0,128,1,GL_RGBA,GL_UNSIGNED_BYTE,pixels.data());
    assert(pixels[0]==0xff000000 && pixels[16]==0xff112255 && glGetError()==GL_NO_ERROR);
    glDeleteTextures(1,&texture); glDeleteSamplers(1,&sampler); glDeleteVertexArrays(1,&array);
    glDeleteBuffers(1,&buffer); glDeleteFramebuffers(1,&fbo);
    video::close();
    assert(!video::edgeAA());
    puts("PASS edge filter preserved GLES state, image colors and black bars");
}

int main(int argc, char** argv) {
    assert(argc==3);
    checkEdgeState();
    ANativeWindow wide{800,450}, tall{480,720}, thor{1920,1080}, classic{640,480}, odd{861,367};
    std::array<int16_t,32768> pcm{};
    int introTick=0;
    struct Boot { int scale; bool fast; bool nativeGpu=false; };
    for (auto [scale,fast,nativeGpu] : {Boot{1,false}, {1,true}, {2,true}, {3,true}, {4,true}, {5,true}, {6,true}, {1,true,true}}) {
        int samples=0, images=0, tick=0;
        assert(video::open(&wide));
        assert(video::outputWidth()==0 && video::outputHeight()==0);
        if (!fast) assert(player::setFastBoot(false)); // Default on each subsequent launch.
        assert(!player::setTexture(4));
        assert(!player::setEffects(4,false,false,false));
        if (scale==4) assert(player::setTexture(2));
        if (scale==5) assert(player::setEffects(3,true,false,false));
        assert(player::boot(argv[1],argv[2],argv[2],scale,nativeGpu));
        assert(!player::setFastBoot(!fast));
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
        assert(tick<900 && samples>0);
        if (!fast) {
            assert(images>5);
            introTick=tick;
        } else {
            assert(images==0 && tick<introTick);
            printf("PASS OpenBIOS Fast Boot reached test program %d frames sooner\n",introTick-tick);
        }
        auto step=[&](bool present=true) {
            const unsigned before=swaps;
            const int n=player::run(0,pcm.data(),pcm.size(),present);
            assert(n>=0 && n<=int(pcm.size()));
            assert(swaps==before+unsigned(present));
            assert(!memcmp(player::ram()+0x20000,"MISTFALL",8));
        };
        step();
        checkView(scale,scale>1||nativeGpu,scale>=3||nativeGpu,scale==4 ? 2 : 0);
        if (scale==4) {
            assert(player::setTexture(0));
            step(); step();
            checkView(scale,true,true,0);
        }
        checkOutput(tall,0,180,480,360);
        auto aspect=[&](unsigned mode) {
            assert(player::setAspect(mode));
            step(); step();
            assert(player::videoInfo().scale==unsigned(scale));
            assert(player::videoInfo().wide==(mode==1));
        };
        aspect(1); checkOutput(tall,0,225,480,270);
        aspect(2); checkOutput(tall,0,0,480,720);
        assert(!player::setAspect(3));
        step(); checkOutput(tall,0,0,480,720);
        assert(video::attach(&thor));
        assert(video::outputWidth()==0 && video::outputHeight()==0);
        aspect(0); assert(checkOutput(thor,240,0,1440,1080)==0);
        assert(!video::edgeAA());
        if (scale==3 || scale==5 || scale==6) {
            video::setEdgeAA(true);
            step(false);
            assert(!video::edgeAA());
            step();
            assert(video::edgeAA());
            const auto edges=checkOutput(thor,240,0,1440,1080,true);
            assert(edges>100);
            step();
            assert(checkOutput(thor,240,0,1440,1080,true)==edges);
            video::setEdgeAA(false);
            step();
            assert(!video::edgeAA() && checkOutput(thor,240,0,1440,1080)==0);
            printf("PASS %dx edge smoothing, %u midtones with straight lines preserved\n",scale,edges);
        }
        if (scale>=5) {
            video::setCrisp(false);
            step();
            const auto blended=checkOutput(thor,240,0,1440,1080);
            assert(blended>0);
            video::setCrisp(true);
            step();
            assert(checkOutput(thor,240,0,1440,1080)==0);
            printf("PASS %dx output at 1440x1080, %u interpolated pixels with linear, zero with crisp\n",
                   scale,blended);
        }
        aspect(1); checkOutput(thor,0,0,1920,1080);
        assert(video::attach(&classic));
        step(); checkOutput(classic,0,60,640,360);
        aspect(0); checkOutput(classic,0,0,640,480);
        assert(video::attach(&odd));
        step(); checkOutput(odd,186,0,489,367);
        aspect(1); checkOutput(odd,104,0,652,367);
        aspect(2); checkOutput(odd,0,0,861,367);
        assert(video::attach(&tall));
        aspect(0); checkOutput(tall,0,180,480,360);
        printf("PASS %dx output pixels across 4:3, 16:9 and stretch on 4 surfaces\n",scale);
        // The test program consumes GP1 display commands from this mailbox.
        auto gpuCommand=[&](uint32_t command) {
            memcpy(player::ram()+0x20020,&command,4);
            step(); step();
        };
        // 24-bit scanout must return to native dimensions without losing GPU scale.
        gpuCommand(0x08000011);
        const auto movie=player::videoInfo();
        printf("24-bit view %ux%u at %ux internal scale\n",movie.width,movie.height,movie.scale);
        assert(movie.rgb24 && movie.scale==unsigned(scale));
        assert(movie.width==320 && movie.height==224);
        assert(movie.chroma==(scale==5) && movie.precise==(scale==5));
        gpuCommand(0x08000001);
        checkView(scale,scale>1||nativeGpu,scale>=3||nativeGpu,0);
        if (scale==5) {
            // Match the live Original comparison. Require the actual renderer
            // flags and pixels to change and restore without reloading the disc.
            assert(video::attach(&thor));
            auto compare=[&](bool original) {
                assert(player::setScale(original ? 1 : scale));
                assert(player::setTexture(original ? 0 : 3));
                assert(player::setEffects(3,true,false,original));
                video::setEdgeAA(!original);
                gpuCommand(0x08000001);
                checkView(original ? 1 : scale,true,!original,original ? 0 : 3);
                const auto v=player::videoInfo();
                assert(v.precise==!original && v.chroma==!original && !v.hd);
                assert(video::edgeAA()==!original);
                const auto positions=edgeCount(thor);
                assert(original ? positions==176 : positions>528);
                return positions;
            };
            const auto enhanced=compare(false);
            compare(true);
            assert(compare(false)==enhanced);
            video::setEdgeAA(false);
            assert(video::attach(&tall));
            // Change geometry correction independently of JINC2 and movie smoothing.
            for (unsigned mode : {1,2,3}) {
                assert(player::setEffects(mode,true,false,false));
                step(); step();
                checkView(scale,true,mode!=1,3);
                const auto v=player::videoInfo();
                assert(v.precise==(mode==3) && v.chroma);
            }
            assert(player::setEffects(0,false,false,false) && player::setTexture(0));
            step(); step();
            checkView(scale,true,true,0);
            const auto restored=player::videoInfo();
            assert(!restored.precise && !restored.chroma);
            puts("PASS 5x JINC2, PGXP modes, 24-bit smoothing and live Original comparison");
        }
        assert(!player::setScale(0) && !player::setScale(7));
        if (scale>1||nativeGpu) {
            if (scale==2) {
                assert(player::setScale(5));
                step(); step();
                checkView(5,true,false,0);
            }
            assert(player::setScale(1));
            step(); step();
            checkView(1,true,scale>=3||nativeGpu,0);
            if (scale==3) {
                assert(video::attach(&thor));
                step();
                assert(edgeCount(thor)==176);
                // Reproduce Rim Elm's 318x220 active region. Switch while frames
                // are being skipped, then redraw and check the final 1080p image.
                gpuCommand(0x06c70270);
                gpuCommand(0x0704201c);
                for (unsigned n : {3,1,5,1}) {
                    assert(player::setScale(n));
                    step(false); step(false);
                    gpuCommand(0x08000001);
                    const auto v=player::videoInfo();
                    assert(v.gpu && v.pgxp && v.scale==n && v.baseWidth==318 && v.baseHeight==220);
                    assert(v.width==318*n && v.height==220*n);
                    const auto edges=edgeCount(thor);
                    assert(n==5 ? edges>528 : edges==176*n);
                    printf("PASS live %ux at %ux%u, %u distinct edge positions\n",n,v.width,v.height,edges);
                }
                gpuCommand(0x06c60260);
                gpuCommand(0x07042018);
            }
            assert(player::setScale(scale) && player::setFilter(true));
            step(); step();
            if (scale==3) {
                // Ask the test program to render the same triangle again.
                gpuCommand(0x08000001);
                assert(edgeCount(thor)==528);
                printf("PASS physical output detail after redraw: 176 edge positions at 1x, 528 at 3x\n");
                assert(video::attach(&tall));
                step();
            }
            checkView(scale,true,scale>=3||nativeGpu,1);
            if (scale==6) {
                assert(player::setTexture(2));
                step(); step();
                checkView(scale,true,true,2);
            }
            assert(player::setFilter(false));
            step(); step();
        } else {
            assert(!player::setScale(3) && !player::setFilter(true) && !player::setTexture(2));
        }
        // Intermediate fast-forward frames still execute the PS1 program.
        uint8_t counter[4];
        memcpy(counter,player::ram()+0x20008,4);
        step(false); step(false);
        assert(memcmp(counter,player::ram()+0x20008,4));
        step();
        checkView(scale,scale>1||nativeGpu,scale>=3||nativeGpu,0);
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
