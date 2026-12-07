#include <jni.h>
#include <android/log.h>
#include <dlfcn.h>
#include "libretro.h"

#include <mutex>
#include <sstream>
#include <string>

namespace {
constexpr const char* kTag = "RetroPlayerNative";
std::mutex g_mutex;
void* g_core_handle = nullptr;
bool g_initialized = false;
bool g_game_loaded = false;

decltype(&retro_api_version) p_api_version = nullptr;
decltype(&retro_init) p_init = nullptr;
decltype(&retro_deinit) p_deinit = nullptr;
decltype(&retro_set_environment) p_set_environment = nullptr;
decltype(&retro_set_video_refresh) p_set_video_refresh = nullptr;
decltype(&retro_set_audio_sample) p_set_audio_sample = nullptr;
decltype(&retro_set_audio_sample_batch) p_set_audio_sample_batch = nullptr;
decltype(&retro_set_input_poll) p_set_input_poll = nullptr;
decltype(&retro_set_input_state) p_set_input_state = nullptr;
decltype(&retro_load_game) p_load_game = nullptr;
decltype(&retro_unload_game) p_unload_game = nullptr;
decltype(&retro_get_system_info) p_get_system_info = nullptr;

void logMessage(int priority, const char* message) {
    __android_log_print(priority, kTag, "%s", message ? message : "");
}

void videoRefresh(const void*, unsigned, unsigned, size_t) {
    // Step 1 validates opening and decoding setup only. Rendering is Step 2.
}
void audioSample(int16_t, int16_t) {}
size_t audioSampleBatch(const int16_t*, size_t frames) { return frames; }
void inputPoll() {}
int16_t inputState(unsigned, unsigned, unsigned, unsigned) { return 0; }

bool environment(unsigned command, void* data) {
    switch (command) {
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT:
            return data && *static_cast<retro_pixel_format*>(data) == RETRO_PIXEL_FORMAT_XRGB8888;
        case RETRO_ENVIRONMENT_SET_VARIABLES:
        case RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS:
        case RETRO_ENVIRONMENT_SET_MESSAGE:
            return true;
        case RETRO_ENVIRONMENT_GET_VARIABLE: {
            if (!data) return false;
            auto* variable = static_cast<retro_variable*>(data);
            if (!variable->key) return false;
            if (std::string(variable->key) == "ffmpeg_color_space")
                variable->value = "auto";
            else if (std::string(variable->key) == "ffmpeg_temporal_interp")
                variable->value = "disabled";
            else
                variable->value = nullptr;
            return variable->value != nullptr;
        }
        case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE:
            if (data) *static_cast<bool*>(data) = false;
            return true;
        case RETRO_ENVIRONMENT_SET_HW_RENDER:
            // Deliberately decline hardware rendering for this first software-frame milestone.
            return false;
        case RETRO_ENVIRONMENT_GET_LOG_INTERFACE:
            return false;
        default:
            return false;
    }
}

template <typename T>
bool resolve(void* handle, const char* name, T* output, std::string* error) {
    dlerror();
    *output = reinterpret_cast<T>(dlsym(handle, name));
    const char* problem = dlerror();
    if (problem || !*output) {
        if (error) *error += std::string(" ") + name;
        return false;
    }
    return true;
}

void resetCore() {
    if (g_game_loaded && p_unload_game) p_unload_game();
    g_game_loaded = false;
    if (g_initialized && p_deinit) p_deinit();
    g_initialized = false;
    if (g_core_handle) dlclose(g_core_handle);
    g_core_handle = nullptr;
    p_api_version = nullptr; p_init = nullptr; p_deinit = nullptr;
    p_set_environment = nullptr; p_set_video_refresh = nullptr;
    p_set_audio_sample = nullptr; p_set_audio_sample_batch = nullptr;
    p_set_input_poll = nullptr; p_set_input_state = nullptr;
    p_load_game = nullptr; p_unload_game = nullptr; p_get_system_info = nullptr;
}

std::string toString(JNIEnv* env, jstring value) {
    if (!value) return {};
    const char* chars = env->GetStringUTFChars(value, nullptr);
    if (!chars) return {};
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}
} // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_com_retroplayer_app_NativeCoreBridge_nativeStart(
        JNIEnv* env, jobject, jstring corePathValue, jstring mediaPathValue) {
    const std::string corePath = toString(env, corePathValue);
    const std::string mediaPath = toString(env, mediaPathValue);
    if (corePath.empty() || mediaPath.empty())
        return env->NewStringUTF("Core path or video path is empty.");

    std::lock_guard<std::mutex> lock(g_mutex);
    resetCore();

    g_core_handle = dlopen(corePath.c_str(), RTLD_NOW | RTLD_LOCAL);
    if (!g_core_handle) {
        const char* error = dlerror();
        const std::string message = std::string("dlopen failed: ") + (error ? error : "unknown error");
        return env->NewStringUTF(message.c_str());
    }

    std::string missing;
    bool ok = true;
    ok &= resolve(g_core_handle, "retro_api_version", &p_api_version, &missing);
    ok &= resolve(g_core_handle, "retro_init", &p_init, &missing);
    ok &= resolve(g_core_handle, "retro_deinit", &p_deinit, &missing);
    ok &= resolve(g_core_handle, "retro_set_environment", &p_set_environment, &missing);
    ok &= resolve(g_core_handle, "retro_set_video_refresh", &p_set_video_refresh, &missing);
    ok &= resolve(g_core_handle, "retro_set_audio_sample", &p_set_audio_sample, &missing);
    ok &= resolve(g_core_handle, "retro_set_audio_sample_batch", &p_set_audio_sample_batch, &missing);
    ok &= resolve(g_core_handle, "retro_set_input_poll", &p_set_input_poll, &missing);
    ok &= resolve(g_core_handle, "retro_set_input_state", &p_set_input_state, &missing);
    ok &= resolve(g_core_handle, "retro_load_game", &p_load_game, &missing);
    ok &= resolve(g_core_handle, "retro_unload_game", &p_unload_game, &missing);
    ok &= resolve(g_core_handle, "retro_get_system_info", &p_get_system_info, &missing);
    if (!ok) {
        resetCore();
        const std::string message = "Missing Libretro exports:" + missing;
        return env->NewStringUTF(message.c_str());
    }

    const unsigned api = p_api_version();
    if (api != RETRO_API_VERSION) {
        resetCore();
        return env->NewStringUTF("Libretro API version mismatch.");
    }

    p_set_environment(environment);
    p_set_video_refresh(videoRefresh);
    p_set_audio_sample(audioSample);
    p_set_audio_sample_batch(audioSampleBatch);
    p_set_input_poll(inputPoll);
    p_set_input_state(inputState);
    p_init();
    g_initialized = true;

    retro_system_info systemInfo{};
    p_get_system_info(&systemInfo);

    retro_game_info gameInfo{};
    gameInfo.path = mediaPath.c_str();
    if (!p_load_game(&gameInfo)) {
        resetCore();
        return env->NewStringUTF("FFmpeg core initialized, but retro_load_game() could not open this video.");
    }
    g_game_loaded = true;

    std::ostringstream result;
    result << "FFmpeg core initialized and video opened successfully. Core: "
           << (systemInfo.library_name ? systemInfo.library_name : "Unknown")
           << " " << (systemInfo.library_version ? systemInfo.library_version : "");
    logMessage(ANDROID_LOG_INFO, result.str().c_str());
    return env->NewStringUTF(result.str().c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_com_retroplayer_app_NativeCoreBridge_nativeStop(JNIEnv*, jobject) {
    std::lock_guard<std::mutex> lock(g_mutex);
    resetCore();
}
