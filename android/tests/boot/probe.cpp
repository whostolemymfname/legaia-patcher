// Real SwanStation and GLES, offscreen surfaces in place of Android windows.
#include "shim.h"
#include "player.h"
#include <array>
#include <cstring>

static bool containsImage() {
    GLint prior;
    glGetIntegerv(GL_READ_FRAMEBUFFER_BINDING, &prior);
    glBindFramebuffer(GL_READ_FRAMEBUFFER, 0);
    std::vector<uint32_t> frame(288*216);
    glReadPixels(128,100,288,216,GL_RGBA,GL_UNSIGNED_BYTE,frame.data());
    glBindFramebuffer(GL_READ_FRAMEBUFFER, prior);
    return *std::max_element(frame.begin(),frame.end()) != *std::min_element(frame.begin(),frame.end());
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
        assert((scale>1)==player::accelerated());
        if (scale>1) assert(video::r.allocatedW>=1024u*scale);
        // Exercise the real patch parser on two unused words in the test program.
        player::patches("80020010 1357+D0020010 1357+80020012 2468");
        for (int i=0;i<3;i++) assert(player::run(0,pcm.data(),pcm.size())>=0);
        assert(!memcmp(player::ram()+0x20010,"\x57\x13\x68\x24",4));
        player::patches("");
        memset(player::ram()+0x20010,0,4);
        assert(player::run(0,pcm.data(),pcm.size())>=0);
        assert(!memcmp(player::ram()+0x20010,"\0\0\0\0",4));
        printf("PASS %dx, %s, marker at frame %d, %d audio samples, patch set and clear\n",
               scale,player::serial(),tick+1,samples);
        player::stop();
        video::close();
    }
}
