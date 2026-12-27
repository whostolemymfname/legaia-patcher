// Synthetic textured quad on a real SwanStation core and offscreen Mesa GLES.
#include "shim.h"
#include "player.h"
#include "mistfall_textures.h"
#include <array>
#include <cstring>
#include <string>

static const std::string header="filename,width,height,uploads,hits,kind,x,y,bpp,draws,masked,copies,movie_writes\n";
static void checkScan(MistfallScanStats expected, const std::string& rows="") {
    MistfallScanStats s{};
    mistfall_textures_status(&s);
    assert(s.recording==expected.recording && s.uploads==expected.uploads && s.masked==expected.masked &&
           s.pages==expected.pages && s.draws==expected.draws && s.copies==expected.copies && s.movie==expected.movie);
    const auto bytes = mistfall_textures_csv(nullptr,0);
    assert(bytes && bytes < 350*1024);
    std::vector<char> csv(bytes+1);
    assert(!mistfall_textures_csv(csv.data(),bytes) && !csv[0]);
    assert(mistfall_textures_csv(csv.data(),bytes+1)==bytes && !csv[bytes]);
    if (std::string(csv.data(),bytes)!=header+rows) {
        fprintf(stderr,"Unexpected scan:\n%sExpected:\n%s%s",csv.data(),header.c_str(),rows.c_str());
        assert(false);
    }
}

static void checkQuad(bool enhanced, bool aa) {
    GLint prior;
    glGetIntegerv(GL_READ_FRAMEBUFFER_BINDING,&prior);
    glBindFramebuffer(GL_READ_FRAMEBUFFER,0);
    uint32_t pixels[100][100];
    glReadPixels(750,510,100,100,GL_RGBA,GL_UNSIGNED_BYTE,pixels);
    glBindFramebuffer(GL_READ_FRAMEBUFFER,prior);
    assert(glGetError()==GL_NO_ERROR);
    int red=0, transitions=0;
    for (const auto& row : pixels) {
        int changes=0;
        bool previous=false;
        for (auto pixel : row) {
            red += (pixel&255)>224 && (pixel&0xff00)<0x1000;
            const bool green=(pixel&0xff00)>0x8000 && (pixel&255)<32;
            changes+=green!=previous;
            previous=green;
        }
        transitions=std::max(changes,transitions);
    }
    // A magnified 8x8 source cannot produce 40 single-pixel stripe transitions.
    printf("HD %d AA %d: %d red pixels, %d transitions\n",enhanced,aa,red,transitions);
    if (!enhanced) assert(red>300 && !transitions);
    else assert(!red && transitions>=38);
}

int main(int argc, char** argv) {
    assert(argc==4);
    ANativeWindow screen{1600,1120};
    std::array<int16_t,32768> pcm{};
    const std::string row=std::string(argv[3])+",8,8,";
    auto step=[&]() { assert(player::run(0,pcm.data(),pcm.size())>=0); };
    auto redraw=[&](uint32_t selector=0, uint32_t mode=0x08000001) {
        memcpy(player::ram()+0x20024,&selector,4);
        memcpy(player::ram()+0x20020,&mode,4);
        step(); step();
    };
    for (bool hd : {false,true}) {
        mistfall_textures_reset();
        assert(video::open(&screen) && player::setAspect(2));
        assert(player::setEffects(0,true,hd,false));
        assert(player::boot(argv[1],argv[2],argv[2],5));
        for (int i=0;i<240;++i) step();
        assert(!memcmp(player::ram()+0x20000,"MISTFALL",8));
        assert(player::videoInfo().hd==unsigned(hd));
        assert(!mistfall_textures_count() && mistfall_textures_hits()==unsigned(hd));
        checkQuad(hd,false);

        mistfall_textures_scan(1);
        // A static view and a renderer-internal VRAM restore are not game uploads.
        step(); step();
        checkScan({1,0,0,0,0,0,0});
        assert(player::setScale(3));
        step(); step();
        assert(player::videoInfo().scale==3);
        assert(player::setScale(5));
        step(); step();
        assert(player::videoInfo().scale==5);
        assert(!mistfall_textures_count());
        checkScan({1,0,0,0,0,0,0});
        redraw(); redraw();
        const auto two=row+(hd?"2,2":"2,0")+",upload,512,0,,,0,,\n"
            ",,,,,page,512,0,16,2,,,\n,,,2,,summary,,,,2,0,0,0\n";
        assert(mistfall_textures_count()==1);
        checkScan({1,2,0,1,2,0,0},two);
        mistfall_textures_scan(0);
        video::setEdgeAA(true);
        redraw();
        assert(video::edgeAA());
        checkQuad(hd,true);
        checkScan({0,2,0,1,2,0,0},two);
        mistfall_textures_scan(1);
        redraw();
        checkScan({1,3,0,1,3,0,0},row+(hd?"3,3":"3,0")+",upload,512,0,,,0,,\n"
            ",,,,,page,512,0,16,3,,,\n,,,3,,summary,,,,3,0,0,0\n");
        assert(mistfall_textures_hits()==(hd?5u:0u));
        mistfall_textures_reset();
        assert(!mistfall_textures_count() && !mistfall_textures_hits());
        checkScan({});
        video::setEdgeAA(false);
        for (bool next : {!hd,hd}) {
            assert(player::setEffects(0,true,next,false));
            step(); step();
            assert(player::videoInfo().hd==unsigned(next));
            redraw();
            checkQuad(next,false);
        }
        assert(!mistfall_textures_count() && mistfall_textures_hits()==1);
        // A VRAM copy or a textured draw without a fresh upload is useful
        // activity, but neither should invent a replacement filename.
        mistfall_textures_reset();
        mistfall_textures_scan(1);
        redraw(1);
        checkScan({1,0,0,0,0,1,0},",,,0,,summary,,,,0,0,1,0\n");
        redraw(2);
        checkScan({1,0,0,1,1,1,0},",,,,,page,512,0,16,1,,,\n,,,0,,summary,,,,1,0,1,0\n");
        assert(!mistfall_textures_count() && !mistfall_textures_hits());
        mistfall_textures_reset();
        mistfall_textures_scan(1);
        redraw(3);
        checkScan({1,1,1,1,1,0,0},row+"1,0,masked,512,0,,,1,,\n"
            ",,,,,page,512,0,16,1,,,\n,,,1,,summary,,,,1,1,0,0\n");
        assert(mistfall_textures_count()==1 && !mistfall_textures_hits());
        redraw();
        checkScan({1,2,1,1,2,0,0},row+(hd?"2,1":"2,0")+",upload,512,0,,,1,,\n"
            ",,,,,page,512,0,16,2,,,\n,,,2,,summary,,,,2,1,0,0\n");
        assert(mistfall_textures_count()==1 && mistfall_textures_hits()==unsigned(hd));
        mistfall_textures_reset();
        mistfall_textures_scan(1);
        redraw(0,0x08000011);
        assert(player::videoInfo().rgb24 && !mistfall_textures_count());
        checkScan({1,0,0,1,1,0,1},",,,,,page,512,0,16,1,,,\n,,,0,,summary,,,,1,0,0,1\n");
        player::stop();
        video::close();
    }
    // Software rendering can still observe game commands, without GPU replacements.
    mistfall_textures_reset();
    assert(video::open(&screen) && player::setAspect(2));
    assert(player::boot(argv[1],argv[2],argv[2],1));
    for (int i=0;i<240;++i) step();
    assert(!memcmp(player::ram()+0x20000,"MISTFALL",8) && !player::videoInfo().gpu);
    mistfall_textures_scan(1);
    redraw(2);
    checkScan({1,0,0,1,1,0,0},",,,,,page,512,0,16,1,,,\n,,,0,,summary,,,,1,0,0,0\n");
    redraw();
    checkScan({1,1,0,1,2,0,0},row+"1,0,upload,512,0,,,0,,\n"
        ",,,,,page,512,0,16,2,,,\n,,,1,,summary,,,,2,0,0,0\n");
    player::stop();
    video::close();
    puts("PASS OpenGL replacement, AA, live toggles, hits, software and GPU scans, CSV, reset, scales, copies, pages, masks and movies");
}
