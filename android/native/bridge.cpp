#include <jni.h>
#include <android/native_window_jni.h>
#include <cstring>
#include <cstdio>

#include <vector>
#include "mistfall_textures.h"
#include "player.h"
#include "video.h"

namespace {
constexpr int kCard = 131072;
constexpr int kSamples = 32768;
int16_t scratch[kSamples];
bool scanning = false;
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
        jstring path, jstring system, jstring save, jint scale, jstring codes, jbyteArray card, jint aspect,
        jint texture, jboolean crisp, jboolean fastBoot, jboolean nativeGpu,
        jint pgxp, jboolean movies, jboolean edge, jboolean hd) {
    mistfall_textures_reset();
    scanning = false;
    if (!surface(env,target,true) || !player::setAspect(aspect)) return 1;
    video::setCrisp(crisp);
    video::setEdgeAA(edge && (scale > 1 || nativeGpu));
    if (!player::setEffects(pgxp,movies,hd,false) || !player::setFastBoot(fastBoot) || !player::setTexture(texture)) return 2;
    Utf game(env,path), bios(env,system), dir(env,save), mods(env,codes);
    if (!game.value || !bios.value || !dir.value || !mods.value ||
            !player::boot(game.value,bios.value,dir.value,scale,nativeGpu)) return 2;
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
extern "C" JNIEXPORT jint JNICALL JNI(step)(JNIEnv* env,jclass,jint pad,jshortArray pcm,jboolean present) {
    if (env->GetArrayLength(pcm) < kSamples) return -1;
    int n = player::run(pad,scratch,kSamples,present);
    if (n > 0) env->SetShortArrayRegion(pcm,0,n,scratch);
    return n;
}
extern "C" JNIEXPORT jobject JNICALL JNI(memory)(JNIEnv* env,jclass,jboolean card) {
    void* data = card ? player::card() : player::ram();
    return data ? env->NewDirectByteBuffer(data,card ? kCard : 2097152) : nullptr;
}
extern "C" JNIEXPORT jdouble JNICALL JNI(rate)(JNIEnv*,jclass) { return player::fps(); }
extern "C" JNIEXPORT jstring JNICALL JNI(videoInfo)(JNIEnv* env,jclass) {
    const auto v = player::videoInfo();
    char info[640];
    std::snprintf(info,sizeof(info),"{\"gpu\":%u,\"scale\":%u,\"rgb24\":%u,\"pgxp\":%u,"
        "\"downsample\":%u,\"baseWidth\":%u,\"baseHeight\":%u,\"width\":%u,\"height\":%u,\"smooth\":%u,"
        "\"wide\":%u,\"outWidth\":%u,\"outHeight\":%u,\"chroma\":%u,\"precise\":%u,\"edge\":%u,"
        "\"hd\":%u,\"scan\":%u,\"found\":%u,\"hits\":%u}",
        v.gpu,v.scale,v.rgb24,v.pgxp,v.downsample,v.baseWidth,v.baseHeight,v.width,v.height,
        v.smooth,v.wide,video::outputWidth(),video::outputHeight(),v.chroma,v.precise,
        unsigned(video::edgeAA()),v.hd,unsigned(scanning),mistfall_textures_count(),mistfall_textures_hits());
    return env->NewStringUTF(info);
}
extern "C" JNIEXPORT jboolean JNICALL JNI(setAspect)(JNIEnv*,jclass,jint mode) {
    return player::setAspect(mode);
}
extern "C" JNIEXPORT jboolean JNICALL JNI(applyVisuals)(JNIEnv*,jclass,jint scale,jint texture,jboolean crisp,
        jint pgxp,jboolean movies,jboolean edge,jboolean hd,jboolean preview) {
    if (scale < 1 || scale > 6 || texture < 0 || texture > 3 || pgxp < 0 || pgxp > 3) return false;
    if (!player::setScale(preview ? 1 : scale) || !player::setTexture(preview ? 0 : texture) ||
        !player::setEffects(pgxp,movies,hd,preview)) return false;
    video::setCrisp(preview || crisp);
    video::setEdgeAA(!preview && edge);
    return true;
}
extern "C" JNIEXPORT void JNICALL JNI(scan)(JNIEnv*,jclass,jboolean enabled) {
    scanning = enabled;
    mistfall_textures_scan(scanning);
}
extern "C" JNIEXPORT jstring JNICALL JNI(scanCsv)(JNIEnv* env,jclass) {
    if (!mistfall_textures_count()) return nullptr;
    const size_t n = mistfall_textures_csv(nullptr,0);
    if (!n || n > 2048*96+128) return nullptr;
    std::vector<char> data(n+1);
    if (mistfall_textures_csv(data.data(),data.size()) != n) return nullptr;
    return env->NewStringUTF(data.data());
}
extern "C" JNIEXPORT void JNICALL JNI(close)(JNIEnv*,jclass) {
    player::stop();
    video::close();
}
