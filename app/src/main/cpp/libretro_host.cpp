#include <jni.h>
#include <dlfcn.h>

#include <mutex>
#include <sstream>
#include <string>
#include <vector>

namespace {
std::mutex g_mutex;
void* g_core_handle = nullptr;

const char* kRequiredSymbols[] = {
    "retro_api_version",
    "retro_init",
    "retro_deinit",
    "retro_set_environment",
    "retro_set_video_refresh",
    "retro_set_audio_sample",
    "retro_set_audio_sample_batch",
    "retro_set_input_poll",
    "retro_set_input_state",
    "retro_load_game",
    "retro_unload_game",
    "retro_run",
    "retro_get_system_info",
    "retro_get_system_av_info",
};

std::string jstringToString(JNIEnv* env, jstring value) {
    if (value == nullptr) return {};
    const char* chars = env->GetStringUTFChars(value, nullptr);
    if (chars == nullptr) return {};
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}
}  // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_com_retroplayer_app_NativeCoreBridge_nativeLoadCore(
    JNIEnv* env, jobject /* thiz */, jstring core_path) {
    const std::string path = jstringToString(env, core_path);
    if (path.empty()) {
        return env->NewStringUTF("Core path is empty.");
    }

    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_core_handle != nullptr) {
        return env->NewStringUTF("A Libretro core is already loaded.");
    }

    dlerror();
    void* handle = dlopen(path.c_str(), RTLD_NOW | RTLD_LOCAL);
    if (handle == nullptr) {
        const char* error = dlerror();
        const std::string message = std::string("Unable to load core: ") +
                (error != nullptr ? error : "unknown dynamic linker error");
        return env->NewStringUTF(message.c_str());
    }

    std::vector<std::string> missing;
    for (const char* symbol : kRequiredSymbols) {
        dlerror();
        if (dlsym(handle, symbol) == nullptr) {
            missing.emplace_back(symbol);
        }
    }

    if (!missing.empty()) {
        dlclose(handle);
        std::ostringstream message;
        message << "The library is not a complete Libretro core. Missing:";
        for (const auto& symbol : missing) message << " " << symbol;
        const std::string result = message.str();
        return env->NewStringUTF(result.c_str());
    }

    g_core_handle = handle;
    return nullptr;  // null means the core library passed ABI symbol validation.
}

extern "C" JNIEXPORT void JNICALL
Java_com_retroplayer_app_NativeCoreBridge_nativeUnloadCore(
    JNIEnv* /* env */, jobject /* thiz */) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_core_handle != nullptr) {
        dlclose(g_core_handle);
        g_core_handle = nullptr;
    }
}
