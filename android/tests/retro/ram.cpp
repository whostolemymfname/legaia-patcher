#include <jni.h>
#include "player.h"

// Only this fake memory is linked into the offline desktop test.
uint8_t* player::ram() {
    static uint8_t memory[2 * 1024 * 1024];
    return memory;
}

extern "C" JNIEXPORT void JNICALL
Java_com_mistfall_legaia_Retro_setFlag(JNIEnv*, jclass, jboolean on) {
    player::ram()[0x12345] = on ? 1 : 0;
}
