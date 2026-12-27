// All entry points and rcheevos callbacks run on Swan.WORKER. HTTP runs elsewhere.
// The bridge is never exposed to the editor. Only the native dialog can sign in.
#include <jni.h>
#include <algorithm>
#include <cstring>
#include <map>
#include <string>
#include "rc_client.h"
#include "rc_hash.h"
#include "rc_consoles.h"
#include "player.h"

extern "C" {
void* mistfall_cd_open(const char*, uint32_t);
size_t mistfall_cd_read(void*, uint32_t, void*, size_t);
void mistfall_cd_close(void*);
uint32_t mistfall_cd_first(void*);
}

namespace {
rc_client_t* client = nullptr;
bool tracking = false;
struct Request {
    rc_client_t* owner;
    rc_client_server_callback_t callback;
    void* data;
};
std::map<jlong, Request> pending;
jlong nextId = 0;

// A Java invocation is always on the stack when rc_client calls the host.
struct Scope {
    JNIEnv* env;
    jclass host;
    static Scope* current;
    Scope(JNIEnv* e, jclass h): env(e), host(h) { current = this; }
    ~Scope() { current = nullptr; }
    jbyteArray bytes(const char* value) const {
        if (!value) return nullptr;
        auto length = static_cast<jsize>(strlen(value));
        auto out = env->NewByteArray(length);
        if (out) env->SetByteArrayRegion(out,0,length,reinterpret_cast<const jbyte*>(value));
        return out;
    }
    std::string decode(jbyteArray bytes) const {
        const jsize n = bytes ? env->GetArrayLength(bytes) : 0;
        std::string out(n, '\0');
        if (n) env->GetByteArrayRegion(bytes,0,n,reinterpret_cast<jbyte*>(out.data()));
        return out;
    }
};
Scope* Scope::current = nullptr;

uint32_t readRam(uint32_t address, uint8_t* output, uint32_t size, rc_client_t* owner) {
    constexpr uint32_t bytes = 2 * 1024 * 1024;
    if (owner != client || address >= bytes || size > bytes-address) return 0;
    const uint8_t* ram = player::ram();
    if (!ram) return 0;
    memcpy(output,ram+address,size);
    return size;
}

void submit(const rc_api_request_t* request, rc_client_server_callback_t callback, void* data, rc_client_t* owner) {
    const auto& s = *Scope::current;
    if (s.env->ExceptionCheck()) return;
    const auto id = ++nextId;
    pending.emplace(id,Request{owner,callback,data});
    char clause[128];
    rc_client_get_user_agent_clause(owner,clause,sizeof(clause));
    auto method = s.env->GetStaticMethodID(s.host,"send","(JLjava/lang/String;[BLjava/lang/String;)V");
    s.env->CallStaticVoidMethod(s.host,method,id,s.env->NewStringUTF(request->url),
                                s.bytes(request->post_data),s.env->NewStringUTF(clause));
}

void report(const char* state, const char* title = nullptr) {
    const auto& s = *Scope::current;
    if (s.env->ExceptionCheck()) return;
    rc_client_user_game_summary_t summary{};
    if (tracking) rc_client_get_user_game_summary(client,&summary);
    auto method = s.env->GetStaticMethodID(s.host,"report","(Ljava/lang/String;II[B)V");
    s.env->CallStaticVoidMethod(s.host,method,s.env->NewStringUTF(state),
        summary.num_unlocked_achievements,summary.num_core_achievements,s.bytes(title));
}

void event(const rc_client_event_t* ev, rc_client_t* owner) {
    if (owner != client || !tracking) return;
    switch (ev->type) {
        case RC_CLIENT_EVENT_ACHIEVEMENT_TRIGGERED: report("active",ev->achievement->title); break;
        case RC_CLIENT_EVENT_SERVER_ERROR: report("error"); break;
        case RC_CLIENT_EVENT_DISCONNECTED: report("pending"); break;
        case RC_CLIENT_EVENT_RECONNECTED: report("active"); break;
    }
}

void loggedIn(int result, const char*, rc_client_t* owner, void*) {
    if (owner != client) return;
    const auto* user = rc_client_get_user_info(owner);
    if (result != RC_OK || !user || !user->token || !user->username) {
        report(result == RC_INVALID_CREDENTIALS || result == RC_EXPIRED_TOKEN || result == RC_ACCESS_DENIED
               ? "invalid" : "offline");
        return;
    }
    const auto& s = *Scope::current;
    if (s.env->ExceptionCheck()) return;
    auto method = s.env->GetStaticMethodID(s.host,"authenticated","([B[B)V");
    s.env->CallStaticVoidMethod(s.host,method,s.bytes(user->username),s.bytes(user->token));
}

void loaded(int result, const char*, rc_client_t* owner, void*) {
    if (owner != client || result == RC_ABORTED) return;
    auto* game = rc_client_get_game_info(owner);
    tracking = result == RC_OK && game && game->id == 11299 &&
               game->console_id == RC_CONSOLE_PLAYSTATION && !rc_client_get_hardcore_enabled(owner);
    report(tracking ? "active" : (result == RC_OK || result == RC_NOT_FOUND || result == RC_NO_GAME_LOADED ? "unknown" : "failed"));
    if (!tracking) rc_client_unload_game(owner);
}

// Retire the previous client after all of its HTTP completions. A late login
// response can never sign in a new account or re-enable a patched session.
void releaseIfUnused(rc_client_t* owner) {
    if (!owner || owner == client) return;
    for (const auto& item : pending) if (item.second.owner == owner) return;
    rc_client_destroy(owner);
}
void retire() {
    tracking = false;
    auto* previous = client;
    client = nullptr;
    if (previous) rc_client_logout(previous);
    releaseIfUnused(previous);
}
}

#define JNI(name) Java_com_mistfall_legaia_Retro_##name
extern "C" JNIEXPORT void JNICALL JNI(login)(JNIEnv* env, jclass host, jbyteArray user, jbyteArray secret, jboolean token) {
    Scope s(env,host);
    retire();
    client = rc_client_create(readRam,submit);
    if (!client) { report("offline"); return; }
    rc_client_set_hardcore_enabled(client,0);
    rc_client_set_event_handler(client,event);
    const std::string name = s.decode(user);
    std::string key = s.decode(secret);
    if (token) rc_client_begin_login_with_token(client,name.c_str(),key.c_str(),loggedIn,nullptr);
    else rc_client_begin_login_with_password(client,name.c_str(),key.c_str(),loggedIn,nullptr);
    std::fill(key.begin(),key.end(),'\0');
}
extern "C" JNIEXPORT void JNICALL JNI(response)(JNIEnv* env, jclass host, jlong id, jint code, jbyteArray bytes) {
    Scope s(env,host);
    auto it = pending.find(id);
    if (it == pending.end()) return;
    Request request = it->second;
    pending.erase(it);
    auto body = s.decode(bytes);
    rc_api_server_response_t reply{body.c_str(),body.size(),
        code < 0 ? RC_API_SERVER_RESPONSE_RETRYABLE_CLIENT_ERROR : code};
    request.callback(&reply,request.data);
    releaseIfUnused(request.owner);
}
extern "C" JNIEXPORT void JNICALL JNI(startGame)(JNIEnv* env, jclass host, jbyteArray path) {
    Scope s(env,host);
    if (!client || !rc_client_get_user_info(client)) return;
    tracking = false;
    rc_client_unload_game(client);
    auto file = s.decode(path);
    char hash[33]{};
    rc_hash_iterator_t iterator{};
    rc_hash_initialize_iterator(&iterator,file.c_str(),nullptr,0);
    iterator.callbacks.cdreader = {mistfall_cd_open,mistfall_cd_read,mistfall_cd_close,mistfall_cd_first,nullptr};
    const int identified = rc_hash_generate(hash,RC_CONSOLE_PLAYSTATION,&iterator);
    rc_hash_destroy_iterator(&iterator);
    if (!identified) { report("unknown"); return; }
    rc_client_begin_load_game(client,hash,loaded,nullptr);
}
extern "C" JNIEXPORT void JNICALL JNI(endGame)(JNIEnv* env, jclass host) {
    Scope s(env,host);
    tracking = false;
    if (client) rc_client_unload_game(client);
}
extern "C" JNIEXPORT void JNICALL JNI(logout)(JNIEnv* env, jclass host) {
    Scope s(env,host);
    retire();
}
extern "C" JNIEXPORT void JNICALL JNI(tick)(JNIEnv* env, jclass host, jboolean idle) {
    if (!client) return;
    Scope s(env,host);
    if (idle) rc_client_idle(client);
    else if (tracking) rc_client_do_frame(client);
}
