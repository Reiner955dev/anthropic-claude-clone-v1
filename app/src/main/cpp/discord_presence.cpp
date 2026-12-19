#include <jni.h>

#include <atomic>
#include <chrono>
#include <cstdint>
#include <memory>
#include <mutex>
#include <string>
#include <thread>

#define DISCORDPP_IMPLEMENTATION
#include "discordpp.h"

namespace {
std::shared_ptr<discordpp::Client> g_client;
std::mutex g_client_mutex;
std::atomic<bool> g_callbacks_running{false};
std::thread g_callbacks_thread;

std::string from_java(JNIEnv* env, jstring value) {
    if (value == nullptr) return {};
    const char* chars = env->GetStringUTFChars(value, nullptr);
    if (chars == nullptr) return {};
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}

void start_callback_pump() {
    bool expected = false;
    if (!g_callbacks_running.compare_exchange_strong(expected, true)) return;

    g_callbacks_thread = std::thread([] {
        while (g_callbacks_running.load()) {
            discordpp::RunCallbacks();
            std::this_thread::sleep_for(std::chrono::milliseconds(10));
        }
    });
}
}  // namespace

// Stop the callback pump before the shared SDK client is destroyed. This keeps
// the native library unload path from leaving a joinable std::thread behind.
extern "C" JNIEXPORT void JNICALL
JNI_OnUnload(JavaVM*, void*) {
    g_callbacks_running.store(false);
    if (g_callbacks_thread.joinable()) {
        g_callbacks_thread.join();
    }
    std::lock_guard<std::mutex> lock(g_client_mutex);
    g_client.reset();
}

extern "C" JNIEXPORT jboolean JNICALL
Java_dev_reiner955_gamepresence_DiscordNativeBridge_nativeInitialize(
    JNIEnv* env, jobject, jstring application_id) {
    const std::string id = from_java(env, application_id);
    if (id.size() < 17 || id.size() > 20) return JNI_FALSE;

    uint64_t numeric_id = 0;
    try {
        size_t parsed = 0;
        numeric_id = std::stoull(id, &parsed, 10);
        if (parsed != id.size() || numeric_id == 0) return JNI_FALSE;
    } catch (...) {
        return JNI_FALSE;
    }

    auto client = std::make_shared<discordpp::Client>();
    client->SetApplicationId(numeric_id);

    {
        std::lock_guard<std::mutex> lock(g_client_mutex);
        g_client = std::move(client);
    }
    start_callback_pump();
    return JNI_TRUE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_dev_reiner955_gamepresence_DiscordNativeBridge_nativeUpdatePresence(
    JNIEnv* env, jobject, jstring game_name) {
    const std::string title = from_java(env, game_name);
    if (title.empty()) return JNI_FALSE;

    std::lock_guard<std::mutex> lock(g_client_mutex);
    if (!g_client) return JNI_FALSE;

    discordpp::Activity activity;
    activity.SetType(discordpp::ActivityTypes::Playing);
    activity.SetName(title);
    activity.SetDetails("Jugando desde Android");
    activity.SetState("Detectado por GamePresence");

    g_client->UpdateRichPresence(activity, [](const discordpp::ClientResult&) {
        // Discord's asynchronous result is processed by RunCallbacks().
    });
    return JNI_TRUE;
}
