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
// Wire order matches the Screen filter choices in app.js, including the optional detail pass.
void screenFilter(int output) {
    video::setCrisp(output!=1);
    video::setEdgeAA(output==2);
    video::setSmart(output==3 || output==4);
    video::setSharpen(output==4);
}
}
#define JNI(name) Java_com_mistfall_legaia_Swan_##name

extern "C" JNIEXPORT jint JNICALL JNI(launch)(JNIEnv* env, jclass, jobject target,
        jstring path, jstring system, jstring save, jint scale, jstring codes, jbyteArray card, jint aspect,
        jint texture, jint output, jboolean fastBoot, jboolean nativeGpu,
        jint pgxp, jboolean movies, jboolean hd) {
    mistfall_textures_reset();
    if (!surface(env,target,true) || !player::setAspect(aspect)) return 1;
    screenFilter(scale > 1 || nativeGpu ? output : 0);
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
    MistfallScanStats stats{};
    mistfall_textures_status(&stats);
    char info[1024];
    std::snprintf(info,sizeof(info),"{\"gpu\":%u,\"scale\":%u,\"rgb24\":%u,\"pgxp\":%u,"
        "\"downsample\":%u,\"baseWidth\":%u,\"baseHeight\":%u,\"width\":%u,\"height\":%u,\"smooth\":%u,"
        "\"wide\":%u,\"outWidth\":%u,\"outHeight\":%u,\"chroma\":%u,\"precise\":%u,\"edge\":%u,\"smart\":%u,\"sharpen\":%u,"
        "\"hd\":%u,\"scan\":%u,\"found\":%u,\"hits\":%u,\"uploads\":%u,\"masked\":%u,"
        "\"pages\":%u,\"draws\":%u,\"copies\":%u,\"movieWrites\":%u,\"indexedHits\":%u}",
        v.gpu,v.scale,v.rgb24,v.pgxp,v.downsample,v.baseWidth,v.baseHeight,v.width,v.height,
        v.smooth,v.wide,video::outputWidth(),video::outputHeight(),v.chroma,v.precise,
        unsigned(video::edgeAA()),unsigned(video::smart()),unsigned(video::sharpen()),v.hd,stats.recording,mistfall_textures_count(),mistfall_textures_hits(),
        stats.uploads,stats.masked,stats.pages,stats.draws,stats.copies,stats.movie,mistfall_indexed_hits());
    return env->NewStringUTF(info);
}
extern "C" JNIEXPORT jboolean JNICALL JNI(setAspect)(JNIEnv*,jclass,jint mode) {
    return player::setAspect(mode);
}
extern "C" JNIEXPORT jboolean JNICALL JNI(applyVisuals)(JNIEnv*,jclass,jint scale,jint texture,jint output,
        jint pgxp,jboolean movies,jboolean hd,jboolean preview) {
    if (scale < 1 || scale > 6 || texture < 0 || texture > 3 || pgxp < 0 || pgxp > 3) return false;
    if (!player::setScale(preview ? 1 : scale) || !player::setTexture(preview ? 0 : texture) ||
        !player::setEffects(pgxp,movies,hd,preview)) return false;
    screenFilter(preview ? 0 : output);
    return true;
}
extern "C" JNIEXPORT jboolean JNICALL JNI(adaptScale)(JNIEnv*,jclass,jint current,jint next) {
    const auto v=player::videoInfo();
    return v.gpu && !v.rgb24 && v.scale==unsigned(current) && player::setScale(next);
}
extern "C" JNIEXPORT void JNICALL JNI(watchPages)(JNIEnv*,jclass,jboolean capture,jboolean installed) {
    mistfall_indexed_watch(capture,installed);
}
extern "C" JNIEXPORT jboolean JNICALL JNI(textureSwitch)(JNIEnv*,jclass,jboolean hd) {
    return player::setHD(hd);
}
extern "C" JNIEXPORT void JNICALL JNI(portraitWatch)(JNIEnv*,jclass,jint slots) {
    mistfall_portrait_watch(static_cast<unsigned>(slots));
}
extern "C" JNIEXPORT jintArray JNICALL JNI(portraitPixels)(JNIEnv* env,jclass,jint slot) {
    constexpr auto count=MIST_FACE_SIZE*MIST_FACE_SIZE;
    // One worker. Pair each pose with its projected span (Q8) and PGXP flags.
    static uint32_t pixels[count+2];
    pixels[count]=mistfall_portrait(slot,pixels,count,&pixels[count+1]);
    if (!pixels[count]) return nullptr;
    auto result=env->NewIntArray(count+2);
    if (result) env->SetIntArrayRegion(result,0,count+2,reinterpret_cast<const jint*>(pixels));
    std::memset(pixels,0,sizeof(pixels));
    return result;
}
extern "C" JNIEXPORT void JNICALL JNI(autoToggle)(JNIEnv*,jclass,jboolean enabled) {
    mistfall_auto_toggle(enabled);
}
extern "C" JNIEXPORT jbyteArray JNICALL JNI(autoCandidate)(JNIEnv* env,jclass) {
    if (mistfall_auto_candidate(nullptr,0)!=MIST_AUTO_PAGE_BYTES) return nullptr;
    jbyteArray result=env->NewByteArray(MIST_AUTO_PAGE_BYTES);
    if (!result) return nullptr;
    jbyte* bytes=env->GetByteArrayElements(result,nullptr);
    if (!bytes) return nullptr;
    const auto n=mistfall_auto_candidate(reinterpret_cast<uint8_t*>(bytes),MIST_AUTO_PAGE_BYTES);
    env->ReleaseByteArrayElements(result,bytes,n?0:JNI_ABORT);
    return n?result:nullptr;
}
extern "C" JNIEXPORT jboolean JNICALL JNI(autoSubmit)(JNIEnv* env,jclass,jstring id,jintArray rgba) {
    if (!id || env->GetStringLength(id)!=32 || (rgba && env->GetArrayLength(rgba)!=MIST_AUTO_PIXELS))
        return false;
    Utf key(env,id);
    if (!key.value) return false;
    if (!rgba) return mistfall_auto_submit(key.value,nullptr);
    jint *pixels=env->GetIntArrayElements(rgba,nullptr);
    if (!pixels) return false;
    const bool ok=mistfall_auto_submit(key.value,reinterpret_cast<const uint32_t*>(pixels));
    env->ReleaseIntArrayElements(rgba,pixels,JNI_ABORT);
    return ok;
}
extern "C" JNIEXPORT jintArray JNICALL JNI(autoStats)(JNIEnv* env,jclass) {
    unsigned values[5];
    mistfall_auto_stats(values);
    jintArray result=env->NewIntArray(5);
    if (result) env->SetIntArrayRegion(result,0,5,reinterpret_cast<const jint*>(values));
    return result;
}
extern "C" JNIEXPORT jstring JNICALL JNI(pageMatches)(JNIEnv* env,jclass) {
    const size_t n=mistfall_indexed_report(nullptr,0);
    if (n<2 || n>256*1024) return nullptr;
    std::vector<char> data(n+1);
    if (mistfall_indexed_report(data.data(),data.size())!=n) return nullptr;
    return env->NewStringUTF(data.data());
}
extern "C" JNIEXPORT jbyteArray JNICALL JNI(scenePages)(JNIEnv* env,jclass) {
    const size_t n=mistfall_indexed_scene(nullptr,0);
    if (!n || n>48*131120) return nullptr;
    jbyteArray result=env->NewByteArray(static_cast<jsize>(n));
    if (!result) return nullptr;
    jbyte *bytes=env->GetByteArrayElements(result,nullptr);
    if (!bytes) return nullptr;
    bool ok=mistfall_indexed_scene(reinterpret_cast<uint8_t*>(bytes),n)==n;
    env->ReleaseByteArrayElements(result,bytes,ok?0:JNI_ABORT);
    return ok?result:nullptr;
}
extern "C" JNIEXPORT void JNICALL JNI(scan)(JNIEnv*,jclass,jboolean enabled) {
    mistfall_textures_scan(enabled);
}
extern "C" JNIEXPORT jstring JNICALL JNI(scanCsv)(JNIEnv* env,jclass) {
    MistfallScanStats stats{};
    mistfall_textures_status(&stats);
    if (!stats.uploads && !stats.draws && !stats.copies && !stats.movie) return nullptr;
    const size_t n = mistfall_textures_csv(nullptr,0);
    if (!n || n >= 384*1024) return nullptr;
    std::vector<char> data(n+1);
    if (mistfall_textures_csv(data.data(),data.size()) != n) return nullptr;
    return env->NewStringUTF(data.data());
}
extern "C" JNIEXPORT void JNICALL JNI(close)(JNIEnv*,jclass) {
    player::stop();
    mistfall_indexed_watch(0,0);
    video::close();
}
