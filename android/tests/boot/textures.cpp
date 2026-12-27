// Synthetic textured quad on a real SwanStation core and offscreen Mesa GLES.
#include "shim.h"
#include "player.h"
#include "mistfall_textures.h"
#include <array>
#include <cstring>
#include <string>

static std::string catalog() {
    const auto bytes = mistfall_textures_csv(nullptr,0);
    assert(bytes && bytes < 175*1024);
    std::vector<char> csv(bytes+1);
    assert(!mistfall_textures_csv(csv.data(),bytes) && !csv[0]);
    assert(mistfall_textures_csv(csv.data(),bytes+1)==bytes && !csv[bytes]);
    return std::string(csv.data(),bytes);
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
    for (bool hd : {false,true}) {
        mistfall_textures_reset();
        assert(video::open(&screen) && player::setAspect(2));
        assert(player::setEffects(0,true,hd,false));
        assert(player::boot(argv[1],argv[2],argv[2],5));
        auto step=[&]() { assert(player::run(0,pcm.data(),pcm.size())>=0); };
        for (int i=0;i<240;++i) step();
        assert(!memcmp(player::ram()+0x20000,"MISTFALL",8));
        assert(player::videoInfo().hd==unsigned(hd));
        assert(!mistfall_textures_count() && mistfall_textures_hits()==unsigned(hd));
        checkQuad(hd,false);

        auto redraw=[&]() {
            memcpy(player::ram()+0x20020,"\x01\x00\x00\x08",4);
            step(); step();
        };
        mistfall_textures_scan(1);
        redraw(); redraw();
        const std::string header="filename,width,height,uploads,hits\n";
        const auto row=header+argv[3]+",8,8,";
        assert(mistfall_textures_count()==1 && catalog()==row+(hd?"2,2\n":"2,0\n"));
        mistfall_textures_scan(0);
        video::setEdgeAA(true);
        redraw();
        assert(video::edgeAA());
        checkQuad(hd,true);
        assert(catalog()==row+(hd?"2,2\n":"2,0\n"));
        mistfall_textures_scan(1);
        redraw();
        assert(catalog()==row+(hd?"3,3\n":"3,0\n"));
        assert(mistfall_textures_hits()==(hd?5u:0u));
        mistfall_textures_reset();
        assert(catalog()==header && !mistfall_textures_count() && !mistfall_textures_hits());
        video::setEdgeAA(false);
        for (bool next : {!hd,hd}) {
            assert(player::setEffects(0,true,next,false));
            step(); step();
            assert(player::videoInfo().hd==unsigned(next));
            redraw();
            checkQuad(next,false);
        }
        assert(!mistfall_textures_count() && mistfall_textures_hits()==1);
        player::stop();
        video::close();
    }
    puts("PASS OpenGL texture replacement, AA, live toggles, hits, CSV and reset");
}
