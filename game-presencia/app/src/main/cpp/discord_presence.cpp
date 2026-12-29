#define DISCORDPP_IMPLEMENTATION
#include "discordpp.h"

#include <jni.h>
#include <android/log.h>
#include <atomic>
#include <chrono>
#include <memory>
#include <mutex>
#include <string>
#include <thread>

namespace {
constexpr const char* TAG = "GamePresenciaDiscord";
constexpr uint64_t APPLICATION_ID = 1526664152536580196ULL;

std::shared_ptr<discordpp::Client> client;
std::atomic<bool> running{false};
std::thread callbackThread;
std::mutex updateMutex;
bool hasPendingUpdate = false;
std::string pendingDetails;
std::string pendingState;
uint64_t pendingStart = 0;

void logMessage(const char* message) {
    __android_log_print(ANDROID_LOG_INFO, TAG, "%s", message);
}

void callbackLoop() {
    while (running.load()) {
        bool shouldUpdate = false;
        std::string details;
        std::string state;
        uint64_t start = 0;

        {
            std::lock_guard<std::mutex> lock(updateMutex);
            if (hasPendingUpdate) {
                shouldUpdate = true;
                details = pendingDetails;
                state = pendingState;
                start = pendingStart;
                hasPendingUpdate = false;
            }
        }

        if (shouldUpdate && client) {
            discordpp::Activity activity;
            activity.SetType(discordpp::ActivityTypes::Playing);
            activity.SetDetails(details);
            activity.SetState(state);

            if (start > 0) {
                discordpp::ActivityTimestamps timestamps;
                timestamps.SetStart(start);
                activity.SetTimestamps(timestamps);
            }

            // This is the user's original Rich Presence update pattern.
            client->UpdateRichPresence(activity, [](discordpp::ClientResult result) {
                if (result.Successful()) {
                    logMessage("Discord accepted the Rich Presence update.");
                } else {
                    logMessage("Discord rejected the Rich Presence update.");
                }
            });
        }

        discordpp::RunCallbacks();
        std::this_thread::sleep_for(std::chrono::milliseconds(16));
    }
}
}

extern "C"
JNIEXPORT void JNICALL
Java_com_gamepresencia_app_DiscordPresence_nativeStart(JNIEnv*, jobject, jlong appId) {
    if (running.load()) return;

    client = std::make_shared<discordpp::Client>();
    client->SetApplicationId(static_cast<uint64_t>(appId == 0 ? APPLICATION_ID : appId));

    running.store(true);
    callbackThread = std::thread(callbackLoop);
    logMessage("Discord Social SDK RPC client initialized.");
}

extern "C"
JNIEXPORT void JNICALL
Java_com_gamepresencia_app_DiscordPresence_nativeUpdatePresence(
    JNIEnv* env, jobject, jstring detailsValue, jstring stateValue, jlong startSeconds) {
    if (!running.load()) return;

    const char* detailsChars = env->GetStringUTFChars(detailsValue, nullptr);
    const char* stateChars = env->GetStringUTFChars(stateValue, nullptr);

    {
        std::lock_guard<std::mutex> lock(updateMutex);
        pendingDetails = detailsChars ? detailsChars : "Playing";
        pendingState = stateChars ? stateChars : "In game";
        pendingStart = static_cast<uint64_t>(startSeconds);
        hasPendingUpdate = true;
    }

    if (detailsChars) env->ReleaseStringUTFChars(detailsValue, detailsChars);
    if (stateChars) env->ReleaseStringUTFChars(stateValue, stateChars);
}

extern "C"
JNIEXPORT void JNICALL
Java_com_gamepresencia_app_DiscordPresence_nativeStop(JNIEnv*, jobject) {
    running.store(false);
    if (callbackThread.joinable()) callbackThread.join();
    client.reset();
    logMessage("Discord Social SDK RPC client stopped.");
}
