#include <jni.h>
#include <android/native_window_jni.h>
#include <cstring>

#include "player.h"
#include "video.h"

namespace {
constexpr int kCard = 131072;
constexpr int kSamples = 32768;
int16_t scratch[kSamples];
struct Utf {
    JNIEnv* env;
    jstring text;
    const char* value;
    Utf(JNIEnv* env, jstring text):env(env),text(text),value(env->GetStringUTFChars(text,nullptr)) {}
    ~Utf() { if (value) env->ReleaseStringUTFChars(text,value); }
};
bool surface(JNIEnv* env, jobject target, bool init) {
    auto* w = target ? ANativeWindow_fromSurface(env,target) : nullptr;
    if (target && !w) return false;
    const bool ok = init ? video::open(w) : video::attach(w);
    if (w) ANativeWindow_release(w);
    return ok;
}
}
#define JNI(name) Java_com_mistfall_legaia_Swan_##name

extern "C" JNIEXPORT jint JNICALL JNI(launch)(JNIEnv* env, jclass, jobject target,
        jstring path, jstring system, jstring save, jint scale, jstring codes, jbyteArray card) {
    if (!surface(env,target,true)) return 1;
    Utf game(env,path), bios(env,system), dir(env,save), mods(env,codes);
    if (!game.value || !bios.value || !dir.value || !mods.value ||
            !player::boot(game.value,bios.value,dir.value,scale)) return 2;
    // No US stats, card import or patches until the running disc itself is recognized.
    if (strcmp(player::serial(),"SCUS-94254") != 0) return 3;
    if (card) {
        if (env->GetArrayLength(card) != kCard) return 4;
        env->GetByteArrayRegion(card,0,kCard,reinterpret_cast<jbyte*>(player::card()));
        if (env->ExceptionCheck()) return 4;
    }
    player::patches(mods.value);
    return 0;
}
extern "C" JNIEXPORT jboolean JNICALL JNI(display)(JNIEnv* env, jclass, jobject target) {
    return surface(env,target,false);
}
extern "C" JNIEXPORT jint JNICALL JNI(step)(JNIEnv* env,jclass,jint pad,jshortArray pcm) {
    if (env->GetArrayLength(pcm) < kSamples) return -1;
    int n = player::run(pad,scratch,kSamples);
    if (n > 0) env->SetShortArrayRegion(pcm,0,n,scratch);
    return n;
}
extern "C" JNIEXPORT jobject JNICALL JNI(memory)(JNIEnv* env,jclass,jboolean card) {
    void* data = card ? player::card() : player::ram();
    return data ? env->NewDirectByteBuffer(data,card ? kCard : 2097152) : nullptr;
}
extern "C" JNIEXPORT jdouble JNICALL JNI(rate)(JNIEnv*,jclass) { return player::fps(); }
extern "C" JNIEXPORT jboolean JNICALL JNI(accelerated)(JNIEnv*,jclass) { return player::accelerated(); }
extern "C" JNIEXPORT void JNICALL JNI(close)(JNIEnv*,jclass) {
    player::stop();
    video::close();
}
