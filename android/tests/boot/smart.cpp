// Use the actual GLES presenter with a synthetic framebuffer and no disc.
// Bar spacing visits every fractional pixel phase of the measured 5x view.
#include "shim.h"
#include <cmath>

using Image=std::vector<uint32_t>;
static constexpr int W=1590,H=1100,SW=1920,SH=1080;

static uint32_t gray(unsigned v) { return 0xff000000u+v*0x010101u; }
static Image pattern() {
    Image pixels(W*H,gray(0));
    for (int i=0;i<53;++i)
        for (int y=12;y<H-12;++y) pixels[y*W+72+23*i]=gray(255);
    for (int i=0;i<55;++i)
        for (int x=12;x<1320;++x) pixels[(48+17*i)*W+x]=gray(255);
    // Asymmetric midtone step to test both source orientations and overshoot.
    for (int y=64;y<360;++y)
        for (int x=1380;x<1550;++x) pixels[y*W+x]=gray(x<1467?48:184);
    return pixels;
}

static void uploadFrame(const Image& src, bool flip) {
    retro_hw_render_callback hw{};
    hw.context_type=RETRO_HW_CONTEXT_OPENGLES3;
    hw.context_reset=[](){};
    hw.bottom_left_origin=!flip;
    assert(video::hardware(&hw));
    video::geometry(2048,1280);
    video::reset();
    glBindFramebuffer(GL_FRAMEBUFFER,hw.get_current_framebuffer());
    // Any magenta in the image means a stale texel leaked out of the padding.
    glClearColor(1,0,1,1);
    glClear(GL_COLOR_BUFFER_BIT);
    GLint texture;
    glGetFramebufferAttachmentParameteriv(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,
        GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME,&texture);
    glBindTexture(GL_TEXTURE_2D,texture);
    glTexSubImage2D(GL_TEXTURE_2D,0,0,0,W,H,GL_RGBA,GL_UNSIGNED_BYTE,src.data());
    glBindTexture(GL_TEXTURE_2D,0);
    assert(glGetError()==GL_NO_ERROR);
}

static Image display(ANativeWindow screen, bool smart, bool sharpen=false) {
    video::setSmart(smart);
    video::setSharpen(sharpen);
    glViewport(7,9,65,33);
    glEnable(GL_SCISSOR_TEST);
    glScissor(0,0,1,1);
    glEnable(GL_BLEND);
    glEnable(GL_RASTERIZER_DISCARD);
    glColorMask(GL_FALSE,GL_TRUE,GL_TRUE,GL_FALSE);
    glActiveTexture(GL_TEXTURE1);
    auto binding=[](GLenum k){GLint n;glGetIntegerv(k,&n);return n;};
    GLint fbo=binding(GL_DRAW_FRAMEBUFFER_BINDING);
    video::refresh(RETRO_HW_FRAME_BUFFER_VALID,W,H,0);
    assert(!video::failed() && !video::edgeAA());
    assert(binding(GL_ACTIVE_TEXTURE)==GL_TEXTURE1);
    assert(binding(GL_DRAW_FRAMEBUFFER_BINDING)==fbo && binding(GL_READ_FRAMEBUFFER_BINDING)==fbo);
    assert(glIsEnabled(GL_SCISSOR_TEST) && glIsEnabled(GL_BLEND) && glIsEnabled(GL_RASTERIZER_DISCARD));
    GLint vp[4];GLboolean mask[4];
    glGetIntegerv(GL_VIEWPORT,vp);glGetBooleanv(GL_COLOR_WRITEMASK,mask);
    assert(vp[0]==7 && vp[1]==9 && vp[2]==65 && vp[3]==33);
    assert(!mask[0] && mask[1] && mask[2] && !mask[3]);
    glDisable(GL_SCISSOR_TEST);glDisable(GL_BLEND);glDisable(GL_RASTERIZER_DISCARD);
    glColorMask(GL_TRUE,GL_TRUE,GL_TRUE,GL_TRUE);
    glActiveTexture(GL_TEXTURE0);
    Image frame(screen.width*screen.height);
    glBindFramebuffer(GL_READ_FRAMEBUFFER,0);
    glReadPixels(0,0,screen.width,screen.height,GL_RGBA,GL_UNSIGNED_BYTE,frame.data());
    glBindFramebuffer(GL_READ_FRAMEBUFFER,fbo);
    assert(glGetError()==GL_NO_ERROR);
    for (auto p : frame) assert(p==gray(p&255));
    return frame;
}

// Integrate one source texel over each destination pixel analytically. Compare
// total absolute opacity error per bar and count complete losses of a thin line.
static double error(const Image& frame,bool horizontal,bool smart,int w=SW,int h=SH) {
    const int n=horizontal?55:53;
    const double scale=horizontal?double(h)/H:double(w)/W;
    const int fixed=horizontal ? int(24.*w/W) : int(24.*h/H);
    double sum=0;
    int missing=0;
    for (int i=0;i<n;++i) {
        int p=horizontal?48+17*i:72+23*i;
        const double start=p*scale,end=(p+1)*scale;
        double mass=0;
        for (int j=int(start)-3;j<=int(end)+3;++j) {
            double expected=std::max(0.,std::min(end,j+1.)-std::max(start,double(j)));
            double actual=(frame[horizontal?j*w+fixed:fixed*w+j]&255)/255.;
            sum+=std::abs(actual-expected);
            mass+=actual;
        }
        missing+=mass<0.05;
    }
    printf("  %s bars: %d of %d lost, mean coverage error %.5f px\n",
        horizontal?"horizontal":"vertical",missing,n,sum/n);
    if (smart) assert(missing==0);
    return sum/n;
}

int main() {
    ANativeWindow thor{SW,SH},native{W,H},twice{2*W,2*H};
    const Image src=pattern();
    assert(video::open(&thor) && video::setAspect(1));
    uploadFrame(src,false);
    const Image crisp=display(thor,false);
    assert(!video::smart() && video::outputWidth()==SW && video::outputHeight()==SH);
    puts("Crisp 1590x1100 to 1920x1080");
    double ex=error(crisp,false,false),ey=error(crisp,true,false);
    const Image filtered=display(thor,true);
    assert(video::smart() && !video::sharpen());
    puts("Smart 1590x1100 to 1920x1080");
    double sx=error(filtered,false,true),sy=error(filtered,true,true);
    assert(ex>0.1 && ey>0.1 && sx<ex/2 && sy<ey/2);
    const Image sharp=display(thor,true,true);
    assert(video::smart() && video::sharpen());
    int differences=0;
    for (int x=1700;x<1840;++x) {
        int v=sharp[185*SW+x]&255;
        assert(v>=47 && v<=185);
        if (x<1760) assert(v==48);
        if (x>1780) assert(v==184);
        differences+=sharp[185*SW+x]!=filtered[185*SW+x];
    }
    printf("Sharpen midtone edge, changed samples = %d, no overshoot\n",differences);
    assert(sharp!=filtered);
    video::setEdgeAA(true);
    video::refresh(RETRO_HW_FRAME_BUFFER_VALID,W,H,0);
    assert(video::edgeAA() && !video::smart() && !video::sharpen());
    assert(display(thor,true)==filtered);
    assert(display(thor,false)==crisp);
    assert(!video::smart() && !video::sharpen());
    assert(video::setAspect(0));
    const Image bars=display(thor,true);
    assert(video::outputWidth()==1440 && video::outputHeight()==1080);
    for (int i=0;i<SW*SH;++i)
        if (i%SW<240 || i%SW>=1680) assert(bars[i]==gray(0));
    ANativeWindow small{887,601};
    assert(video::setAspect(2) && video::attach(&small));
    const Image reduced=display(small,true);
    puts("Smart 1590x1100 to 887x601");
    assert(error(reduced,false,true,small.width,small.height)<0.1);
    assert(error(reduced,true,true,small.width,small.height)<0.1);
    assert(video::attach(&native));
    assert(display(native,true)==src);
    assert(video::attach(&twice));
    const Image enlarged=display(twice,true);
    for (int i=0;i<twice.width*twice.height;++i)
        assert(enlarged[i]==src[(i/twice.width/2)*W+i%twice.width/2]);
    video::destroy();
    video::close();
    assert(!video::smart() && !video::sharpen());
    assert(video::open(&thor) && video::setAspect(1));
    uploadFrame(src,true);
    const Image flipped=display(thor,true);
    assert(flipped[(SH-1-185)*SW+1750]==gray(48) && flipped[185*SW+1750]==gray(0));
    video::destroy();
    video::close();
    puts("PASS Smart scaling, stale edges, sharpen, bars, orientation, exact 1x/2x and shared GLES state");
}
