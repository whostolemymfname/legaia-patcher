// A real PS1 indexed quad and GLES backend. Install using the reported page
// name, then check actual sub-texel color transitions and transparent fallback.
#include <EGL/egl.h>
#include <GLES3/gl3.h>
#include <dlfcn.h>
#include <cstring>

// Count only uploads of actual 4× pages in the core's GLES dispatch table.
// A count based on matching draws alone would miss evictions every frame.
static unsigned uploads;
static void countPage(GLenum target, GLint level, GLint internal, GLsizei width,
                      GLsizei height, GLint border, GLenum format, GLenum type, const void* pixels) {
    if (width==1024 && height==1024 && internal==GL_RGBA8 && pixels) ++uploads;
    glTexImage2D(target,level,internal,width,height,border,format,type,pixels);
}
template<typename F> static F track(const char* name, F address) {
    return strcmp(name,"glTexImage2D")==0 ? reinterpret_cast<F>(countPage) : address;
}
#define eglGetProcAddress(name) track(name,eglGetProcAddress(name))
#define dlsym(handle,name) track(name,dlsym(handle,name))
#include "shim.h"
#undef dlsym
#undef eglGetProcAddress
#include "player.h"
#include "mistfall_textures.h"
#include <array>
#include <filesystem>
#include <string>

static std::string report() {
    const auto n=mistfall_indexed_report(nullptr,0);
    assert(n>=2 && n<256*1024);
    std::vector<char> bytes(n+1,'x');
    assert(!mistfall_indexed_report(bytes.data(),n) && !bytes[0]);
    assert(mistfall_indexed_report(bytes.data(),n+1)==n && !bytes[n]);
    return {bytes.data(),n};
}

static void checkMatches(const std::vector<std::string>& ids) {
    const auto json=report();
    // The probe draws each palette once per redraw in separate single-pass batches.
    const unsigned pages=ids.size();
    const unsigned total=mistfall_indexed_hits();
    assert(pages && total>0 && total%pages==0);
    const auto draws=std::to_string(total/pages);
    assert(json.front()=='[' && json.back()==']');
    assert(std::count(json.begin(),json.end(),'{')==int(pages));
    for (const auto& key:ids) {
        const auto row="{\"id\":\""+key+"\",\"matches\":"+draws+",\"batches\":"+draws+"}";
        assert(json.find(row)!=std::string::npos);
    }
    printf("%u page%s, %s matches and batches each\n",pages,pages==1?"":"s",draws.c_str());
}

static void sample(bool enhanced, int expectedTransitions) {
    GLint prior;
    glGetIntegerv(GL_READ_FRAMEBUFFER_BINDING,&prior);
    glBindFramebuffer(GL_READ_FRAMEBUFFER,0);
    uint32_t pixels[100][180];
    glReadPixels(750,460,180,100,GL_RGBA,GL_UNSIGNED_BYTE,pixels);
    glBindFramebuffer(GL_READ_FRAMEBUFFER,prior);
    assert(glGetError()==GL_NO_ERROR);
    int red=0, blue=0, transitions=0;
    for (const auto& row : pixels) {
        int changes=0;
        bool previous=false;
        for (auto pixel : row) {
            red += (pixel&255)>224 && (pixel&0xff00)<0x1000;
            blue += (pixel&0xff0000)>0xe00000 && (pixel&0xff00)<0x1000 && (pixel&255)<32;
            bool green=(pixel&0xff00)>0x8000 && (pixel&255)<32;
            changes+=green!=previous;
            previous=green;
        }
        transitions=std::max(changes,transitions);
    }
    printf("Indexed %s: %d original red, %d other palette blue, %d green transitions\n",
            enhanced?"HD":"original",red,blue,transitions);
    assert(blue>1500); // The second quad must never inherit the first quad's replacement.
    if (enhanced) assert(red>=740 && red<=860 && transitions>=expectedTransitions-2);
    else assert(red>1500 && !transitions);
}

static std::array<unsigned,5> autoStats() {
    std::array<unsigned,5> s{};
    mistfall_auto_stats(s.data());
    return s;
}

static int automatic(char** argv) {
    ANativeWindow screen{1600,1120};
    std::array<int16_t,32768> pcm{};
    auto step=[&]() { assert(player::run(0,pcm.data(),pcm.size())>=0); };
    auto redraw=[&](int n,unsigned selector=1,unsigned mode=0x08000001) {
        for (int i=0;i<n;++i) {
            memcpy(player::ram()+0x20024,&selector,4);
            memcpy(player::ram()+0x20020,&mode,4);
            step(); step();
        }
    };
    std::vector<uint8_t> page(MIST_AUTO_PAGE_BYTES);
    auto available=[]() { return mistfall_auto_candidate(nullptr,0)!=0; };
    auto candidate=[&]() {
        assert(available());
        assert(!mistfall_auto_candidate(page.data(),page.size()-1));
        assert(mistfall_auto_candidate(page.data(),page.size())==page.size());
        assert(!available()); // only one outstanding request
        return std::string(reinterpret_cast<const char*>(page.data()),32);
    };
    // Java packs 0xRRGGBBAA. Alternate black and green with transparent lower half.
    std::vector<uint32_t> rgba(MIST_AUTO_PIXELS);
    for (int y=0;y<16;++y) for (int x=0;x<32;++x)
        rgba[1024*y+x]=x%2 ? 0x00ff00ffu : 0x000000ffu;
    std::string red;
    for (bool manual : {false,true}) {
        mistfall_textures_reset();
        assert((autoStats()==std::array<unsigned,5>{}));
        assert(video::open(&screen) && player::setAspect(2));
        assert(player::setEffects(0,true,manual,false));
        uploads=0;
        assert(player::boot(argv[1],argv[2],argv[2],4));
        mistfall_indexed_watch(0,manual);
        mistfall_auto_toggle(0); // prime mirror before the game uploads
        for (int i=0;i<240;++i) step();
        assert(!memcmp(player::ram()+0x20000,"MISTFALL",8));
        redraw(4);
        assert(!available() && !autoStats()[0]);
        sample(manual,32);
        assert(player::setHD(true));
        step(); step();
        mistfall_auto_toggle(1);
        redraw(3);
        assert(!available());
        redraw(1);
        assert(autoStats()[0]==(manual ? 1u : 2u));
        if (manual) {
            // The manual file must win. Only the untouched blue palette
            // remains eligible even though both pages use the same indices.
            const auto other=candidate();
            assert(other!=red && page[49]==124);
            assert(mistfall_auto_submit(other.c_str(),nullptr));
            assert(!available() && autoStats()[4]==1);
            sample(true,32);
            mistfall_auto_toggle(0);
            assert(player::setHD(false));
            step(); step(); redraw(1);
            sample(false,0);
            assert(!autoStats()[4]);
            assert(player::setHD(true));
            step(); step(); redraw(1);
            sample(true,32);
            assert(autoStats()[4]==1);
        } else {
            auto late=candidate();
            mistfall_auto_toggle(0);
            assert(!mistfall_auto_submit(late.c_str(),rgba.data()));
            assert(!available());
            mistfall_auto_toggle(1);
            redraw(4);
            for (int i=0;i<2;++i) {
                auto id=candidate();
                assert(!mistfall_auto_submit("unknown",rgba.data()));
                if (page[48]==31 && !page[49]) {
                    red=id;
                    assert(mistfall_auto_submit(red.c_str(),rgba.data()));
                } else {
                    assert(page[49]==124 && mistfall_auto_submit(id.c_str(),nullptr));
                }
                assert(!mistfall_auto_submit(id.c_str(),rgba.data()));
            }
            assert(!red.empty() && !available());
            assert(!autoStats()[1] && !autoStats()[2] && autoStats()[3]==1);
            redraw(3);
            sample(true,32);
            assert(report()=="[]" && !mistfall_indexed_hits());
            const auto first=autoStats();
            assert(first[0]==2 && first[1]==1 && first[2]==3 && !first[4]);
            mistfall_auto_toggle(0);
            redraw(4);
            sample(false,0);
            assert(!available() && !autoStats()[1] && autoStats()[2]==3);
            mistfall_auto_toggle(1);
            assert(!autoStats()[1]);
            redraw(1);
            sample(true,32);
            assert(autoStats()[1]==1 && autoStats()[2]==4 && uploads==1);
            for (int i=0;i<92;++i) step();
            assert(!autoStats()[1]); // age out without a new bind
            if (std::string(argv[6])=="auto4") {
                redraw(4,2);
                assert(autoStats()[0]==26);
                for (int i=0;i<23;++i) {
                    const auto id=candidate();
                    assert(id!=red && mistfall_auto_submit(id.c_str(),rgba.data()));
                }
                redraw(5,2);
                auto full=autoStats();
                assert(full[1]==24 && full[3]==24 && uploads==24 && !available());
                printf("Automatic HD: %u discoveries, %u active, %u GL uploads. No hot-page churn.\n",
                        full[0],full[1],uploads);
                for (int i=0;i<92;++i) step();
                // A different scene only uses the 25th palette. It can
                // now take an idle slot without growing either cache.
                redraw(4,3);
                auto cold=candidate();
                assert(page[48]==32 && page[49]==3);
                assert(mistfall_auto_submit(cold.c_str(),rgba.data()));
                redraw(2,3);
                assert(!available() && autoStats()[3]==24 && autoStats()[1]==1 && uploads==25);
            }
            redraw(4,1,0x08000011); // 24-bit movie display
            assert(!available());
            assert(!std::rename(argv[4],(std::string(argv[3])+"/vram-write-"+red+".png").c_str()));
        }
        player::stop();
        mistfall_indexed_watch(0,0);
        video::close();
        assert(!available() && !mistfall_auto_submit(red.c_str(),rgba.data()));
    }
    printf("PASS automatic 4×, Original / HD switches, rejection, manual priority and active counts\n");
    return 0;
}

int main(int argc, char** argv) {
    assert(argc==7);
    if (!strncmp(argv[6],"auto",4)) return automatic(argv);
    const int scale=std::stoi(argv[5]);
    assert(scale==4 || scale==5);
    ANativeWindow screen{1600,1120};
    std::array<int16_t,32768> pcm{};
    auto step=[&]() { assert(player::run(0,pcm.data(),pcm.size())>=0); };
    auto redraw=[&]() {
        uint32_t mode=0x08000001;
        memcpy(player::ram()+0x20020,&mode,4);
        step(); step();
    };
    std::string page,id,other;
    std::vector<std::string> keys;
    for (int count : {0,1,2}) {
        const bool installed=count>0;
        mistfall_textures_reset();
        assert(report()=="[]" && !mistfall_indexed_hits());
        assert(video::open(&screen) && player::setAspect(2));
        assert(player::setEffects(0,true,installed,false));
        uploads=0;
        assert(player::boot(argv[1],argv[2],argv[2],scale));
        mistfall_indexed_watch(count<2,1);
        for (int i=0;i<240;++i) step();
        assert(!memcmp(player::ram()+0x20000,"MISTFALL",8));
        redraw();
        if (count<2) sample(installed,8*scale);
        if (!installed) {
            assert(report()=="[]");
            const size_t length=mistfall_indexed_scene(nullptr,0);
            constexpr size_t record=48+256*256*2;
            assert(length>=2*record && length%record==0 && length<=48*record);
            std::vector<uint8_t> bytes(length);
            assert(!mistfall_indexed_scene(bytes.data(),length-1));
            assert(mistfall_indexed_scene(bytes.data(),length)==length);
            for (size_t i=0;i<length;i+=record) {
                uint32_t meta[4];
                memcpy(meta,bytes.data()+i+32,sizeof(meta));
                if (meta[0]!=512 || meta[1]!=0 || !meta[3]) continue;
                std::string key(reinterpret_cast<char*>(bytes.data()+i),32);
                keys.push_back(key);
                const uint8_t* pixel=bytes.data()+i+48;
                if (pixel[0]==31 && pixel[1]==0) id=key;
                if (pixel[0]==0 && pixel[1]==124) other=key;
            }
            assert(!id.empty() && !other.empty() && id!=other);
            assert(keys.size()==(scale==4?24:2));
            assert(id.find_first_not_of("0123456789abcdef")==std::string::npos);
            page=std::string(argv[3])+"/vram-write-"+id+".png";
            printf("Matching %s\n",id.c_str());
        } else if (count==1) {
            checkMatches({id});
            const auto before=mistfall_indexed_hits();
            for (int filter : {1,2,3,0}) {
                assert(player::setTexture(filter));
                step(); step(); redraw();
                sample(true,8*scale);
            }
            assert(mistfall_indexed_hits()>before);
            for (bool enabled : {false,true}) {
                assert(player::setEffects(0,true,enabled,false));
                step(); step(); redraw();
                sample(enabled,8*scale);
                const auto snapshot=report();
                redraw();
                assert((report()!=snapshot)==enabled);
                checkMatches({id});
            }
            if (scale==4) {
                // The 4× texture remains installed under both Thor presets.
                // At 3× two adjacent stripes alias, while 5× resolves all four.
                for (unsigned renderer : {3u,5u}) {
                    assert(player::setScale(renderer));
                    step(); step(); redraw();
                    assert(player::videoInfo().scale==renderer);
                    printf("4× texture at %u× internal resolution\n",renderer);
                    sample(true,renderer==3 ? 16 : 32);
                }
            }
        } else {
            assert(!mistfall_indexed_scene(nullptr,0));
            checkMatches(keys);
            if (scale==4) {
                for (int i=0;i<4;++i) redraw();
                checkMatches(keys);
                printf("4× pack GPU uploads after repeated draws: %u\n",uploads);
                assert(uploads==keys.size());
            }
            // With no capture, disabling HD can bypass page matching. The
            // upload mirror must still support re-enabling without a new scan.
            assert(player::setEffects(0,true,false,false));
            step(); step(); redraw();
            const auto off=report();
            redraw();
            assert(report()==off);
            assert(player::setEffects(0,true,true,false));
            step(); step(); redraw();
            assert(report()!=off);
            checkMatches(keys);
        }
        player::stop();
        video::close();
        if (!installed) assert(!std::rename(argv[4],page.c_str()));
        if (count==1) for (const auto& key:keys) if (key!=id)
            assert(std::filesystem::copy_file(page,std::string(argv[3])+"/vram-write-"+key+".png"));
    }
    mistfall_indexed_watch(0,0);
    assert(report()=="[]");
}
