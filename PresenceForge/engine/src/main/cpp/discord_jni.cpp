#define DISCORDPP_IMPLEMENTATION
#include "discordpp.h"

#include <android/log.h>
#include <jni.h>

#include <atomic>
#include <chrono>
#include <cstdint>
#include <future>
#include <memory>
#include <mutex>
#include <sstream>
#include <string>
#include <thread>

namespace {

constexpr const char* kLogTag = "PresenceForgeJNI";

std::string jstringToStdString(JNIEnv* env, jstring value) {
    if (value == nullptr) return {};
    const char* utf = env->GetStringUTFChars(value, nullptr);
    if (utf == nullptr) return {};
    std::string result(utf);
    env->ReleaseStringUTFChars(value, utf);
    return result;
}

std::string sanitizePipe(const std::string& input) {
    std::string out = input;
    for (char& ch : out) {
        if (ch == '|' || ch == '\n' || ch == '\r') ch = ' ';
    }
    return out;
}

discordpp::ActivityTypes toSdkActivityType(jint ordinal) {
    switch (ordinal) {
        case 0: return discordpp::ActivityTypes::Playing;
        case 1: return discordpp::ActivityTypes::Streaming;
        case 2: return discordpp::ActivityTypes::Listening;
        case 3: return discordpp::ActivityTypes::Watching;
        case 4: return discordpp::ActivityTypes::CustomStatus;
        case 5: return discordpp::ActivityTypes::Competing;
        case 6: return discordpp::ActivityTypes::HangStatus;
        default: return discordpp::ActivityTypes::Playing;
    }
}

discordpp::StatusDisplayTypes toSdkStatusDisplay(jint ordinal) {
    switch (ordinal) {
        case 0: return discordpp::StatusDisplayTypes::Name;
        case 1: return discordpp::StatusDisplayTypes::State;
        case 2: return discordpp::StatusDisplayTypes::Details;
        default: return discordpp::StatusDisplayTypes::Name;
    }
}

discordpp::ActivityPartyPrivacy toSdkPartyPrivacy(jint ordinal) {
    return ordinal == 1 ? discordpp::ActivityPartyPrivacy::Public : discordpp::ActivityPartyPrivacy::Private;
}

struct PublishOutcome {
    bool ok = false;
    int32_t errorCode = 0;
    int32_t errorType = 0;
    bool retryable = false;
    float retryAfterSec = 0.0f;
    std::string message;
};

class NativeBridgeState {
public:
    std::string init(uint64_t appId) {
        std::lock_guard<std::mutex> lock(mutex_);
        if (!client_ || currentAppId_ != appId) {
            client_ = std::make_shared<discordpp::Client>();
            client_->AddLogCallback(
                [](auto message, auto severity) {
                    __android_log_print(
                        ANDROID_LOG_INFO, kLogTag, "[SDK %d] %s",
                        static_cast<int>(severity), message.c_str()
                    );
                },
                discordpp::LoggingSeverity::Info
            );
            currentAppId_ = appId;
        }
        client_->SetApplicationId(appId);
        startPumpLocked();
        __android_log_print(
            ANDROID_LOG_INFO, kLogTag, "Initialized Discord Social SDK client appId=%llu",
            static_cast<unsigned long long>(appId)
        );
        return "OK|Initialized";
    }

    PublishOutcome publish(const discordpp::Activity& activity) {
        std::shared_ptr<discordpp::Client> localClient;
        {
            std::lock_guard<std::mutex> lock(mutex_);
            localClient = client_;
        }
        if (!localClient) {
            return PublishOutcome{false, -1, 3, false, 0.0f, "Client not initialized"};
        }

        auto promise = std::make_shared<std::promise<PublishOutcome>>();
        auto future = promise->get_future();
        auto settled = std::make_shared<std::atomic<bool>>(false);

        localClient->UpdateRichPresence(
            activity,
            [promise, settled](const discordpp::ClientResult& result) {
                if (settled->exchange(true)) return;
                PublishOutcome outcome;
                outcome.ok = result.Successful();
                outcome.errorCode = result.ErrorCode();
                outcome.errorType = static_cast<int32_t>(result.Type());
                outcome.retryable = result.Retryable();
                outcome.retryAfterSec = result.RetryAfter();
                outcome.message = outcome.ok ? "Rich Presence updated" : result.ToString();
                promise->set_value(std::move(outcome));
            }
        );

        if (future.wait_for(std::chrono::seconds(10)) == std::future_status::timeout) {
            if (!settled->exchange(true)) {
                return PublishOutcome{
                    false, -2, 9, true, 3.0f,
                    "RPC timeout: Discord Android app did not respond."
                };
            }
        }
        return future.get();
    }

    // Queries the real connected Discord user via Client::GetDiscordClientConnectedUser (verified in discordpp.h:5591)
    std::string getConnectedUser(uint64_t appId) {
        std::shared_ptr<discordpp::Client> localClient;
        {
            std::lock_guard<std::mutex> lock(mutex_);
            localClient = client_;
        }
        if (!localClient || appId == 0) {
            return "NONE|Client not initialized";
        }

        auto promise = std::make_shared<std::promise<std::string>>();
        auto future = promise->get_future();
        auto settled = std::make_shared<std::atomic<bool>>(false);

        localClient->GetDiscordClientConnectedUser(
            appId,
            [promise, settled](discordpp::ClientResult result, std::optional<discordpp::UserHandle> user) {
                if (settled->exchange(true)) return;
                if (result.Successful() && user.has_value()) {
                    const std::string displayName = sanitizePipe(user->DisplayName());
                    const std::string username = sanitizePipe(user->Username());
                    if (!username.empty() || !displayName.empty()) {
                        promise->set_value("USER|" + displayName + "|" + username);
                        return;
                    }
                }
                promise->set_value("NONE|" + sanitizePipe(result.Successful() ? "No user returned" : result.ToString()));
            }
        );

        if (future.wait_for(std::chrono::seconds(4)) == std::future_status::timeout) {
            if (!settled->exchange(true)) {
                return "NONE|User lookup timed out";
            }
        }
        return future.get();
    }

    std::string clear() {
        std::shared_ptr<discordpp::Client> localClient;
        {
            std::lock_guard<std::mutex> lock(mutex_);
            localClient = client_;
        }
        if (!localClient) return "OK|Already cleared";
        localClient->ClearRichPresence();
        return "OK|Cleared";
    }

    void shutdown() {
        std::thread toJoin;
        {
            std::lock_guard<std::mutex> lock(mutex_);
            pumping_.store(false);
            if (callbackThread_.joinable()) toJoin = std::move(callbackThread_);
            client_.reset();
            currentAppId_ = 0;
        }
        if (toJoin.joinable()) toJoin.join();
    }

private:
    void startPumpLocked() {
        if (pumping_.exchange(true)) return;
        callbackThread_ = std::thread([this]() {
            while (pumping_.load()) {
                discordpp::RunCallbacks();
                std::this_thread::sleep_for(std::chrono::milliseconds(16));
            }
        });
    }

    std::mutex mutex_;
    std::shared_ptr<discordpp::Client> client_;
    uint64_t currentAppId_ = 0;
    std::atomic<bool> pumping_{false};
    std::thread callbackThread_;
};

NativeBridgeState& bridge() {
    static NativeBridgeState instance;
    return instance;
}

std::string encodeOutcome(const PublishOutcome& o) {
    std::ostringstream ss;
    if (o.ok) {
        ss << "OK|" << o.message;
    } else {
        ss << "ERR|" << o.errorCode << "|" << o.errorType << "|"
           << (o.retryable ? 1 : 0) << "|" << o.retryAfterSec << "|" << o.message;
    }
    return ss.str();
}

} // namespace

extern "C" {

JNIEXPORT jstring JNICALL
Java_phaindcrd_presenceforge_engine_NativeDiscordBridge_nativeInit(JNIEnv* env, jobject, jlong appId) {
    return env->NewStringUTF(bridge().init(static_cast<uint64_t>(appId)).c_str());
}

JNIEXPORT jstring JNICALL
Java_phaindcrd_presenceforge_engine_NativeDiscordBridge_nativePublish(
    JNIEnv* env, jobject, jint typeOrdinal, jstring name, jstring details, jstring detailsUrl,
    jstring state, jstring stateUrl, jint statusDisplayOrdinal, jlong startEpochSec, jlong endEpochSec,
    jstring largeImage, jstring largeText, jstring largeUrl, jstring smallImage, jstring smallText,
    jstring smallUrl, jstring inviteCoverImage, jstring btn1Label, jstring btn1Url,
    jstring btn2Label, jstring btn2Url, jstring partyId, jint partyCur, jint partyMax, jint partyPrivacyOrdinal
) {
    discordpp::Activity activity;
    activity.SetType(toSdkActivityType(typeOrdinal));
    activity.SetStatusDisplayType(toSdkStatusDisplay(statusDisplayOrdinal));

    activity.SetSupportedPlatforms(
        static_cast<discordpp::ActivityGamePlatforms>(
            static_cast<int>(discordpp::ActivityGamePlatforms::Desktop) |
            static_cast<int>(discordpp::ActivityGamePlatforms::IOS) |
            static_cast<int>(discordpp::ActivityGamePlatforms::Android)
        )
    );

    const std::string sName = jstringToStdString(env, name);
    const std::string sDetails = jstringToStdString(env, details);
    const std::string sDetailsUrl = jstringToStdString(env, detailsUrl);
    const std::string sState = jstringToStdString(env, state);
    const std::string sStateUrl = jstringToStdString(env, stateUrl);

    if (!sName.empty()) activity.SetName(sName);
    if (!sDetails.empty()) activity.SetDetails(sDetails);
    if (!sDetailsUrl.empty()) activity.SetDetailsUrl(sDetailsUrl);
    if (!sState.empty()) activity.SetState(sState);
    if (!sStateUrl.empty()) activity.SetStateUrl(sStateUrl);

    if (startEpochSec > 0 || endEpochSec > 0) {
        discordpp::ActivityTimestamps timestamps;
        if (startEpochSec > 0) timestamps.SetStart(static_cast<uint64_t>(startEpochSec));
        if (endEpochSec > 0) timestamps.SetEnd(static_cast<uint64_t>(endEpochSec));
        activity.SetTimestamps(timestamps);
    }

    const std::string sLargeImage = jstringToStdString(env, largeImage);
    const std::string sLargeText = jstringToStdString(env, largeText);
    const std::string sLargeUrl = jstringToStdString(env, largeUrl);
    const std::string sSmallImage = jstringToStdString(env, smallImage);
    const std::string sSmallText = jstringToStdString(env, smallText);
    const std::string sSmallUrl = jstringToStdString(env, smallUrl);
    const std::string sInviteCover = jstringToStdString(env, inviteCoverImage);

    if (!sLargeImage.empty() || !sSmallImage.empty() || !sInviteCover.empty()) {
        discordpp::ActivityAssets assets;
        if (!sLargeImage.empty()) assets.SetLargeImage(sLargeImage);
        if (!sLargeText.empty()) assets.SetLargeText(sLargeText);
        if (!sLargeUrl.empty()) assets.SetLargeUrl(sLargeUrl);
        if (!sSmallImage.empty()) assets.SetSmallImage(sSmallImage);
        if (!sSmallText.empty()) assets.SetSmallText(sSmallText);
        if (!sSmallUrl.empty()) assets.SetSmallUrl(sSmallUrl);
        if (!sInviteCover.empty()) assets.SetInviteCoverImage(sInviteCover);
        activity.SetAssets(assets);
    }

    const std::string sB1L = jstringToStdString(env, btn1Label);
    const std::string sB1U = jstringToStdString(env, btn1Url);
    if (!sB1L.empty() && !sB1U.empty()) {
        discordpp::ActivityButton b1;
        b1.SetLabel(sB1L);
        b1.SetUrl(sB1U);
        activity.AddButton(b1);
    }

    const std::string sB2L = jstringToStdString(env, btn2Label);
    const std::string sB2U = jstringToStdString(env, btn2Url);
    if (!sB2L.empty() && !sB2U.empty()) {
        discordpp::ActivityButton b2;
        b2.SetLabel(sB2L);
        b2.SetUrl(sB2U);
        activity.AddButton(b2);
    }

    if (partyCur > 0 && partyMax >= partyCur) {
        discordpp::ActivityParty party;
        const std::string sPartyId = jstringToStdString(env, partyId);
        party.SetId(sPartyId.empty() ? "pf_party" : sPartyId);
        party.SetCurrentSize(partyCur);
        party.SetMaxSize(partyMax);
        party.SetPrivacy(toSdkPartyPrivacy(partyPrivacyOrdinal));
        activity.SetParty(party);
    }

    return env->NewStringUTF(encodeOutcome(bridge().publish(activity)).c_str());
}

JNIEXPORT jstring JNICALL
Java_phaindcrd_presenceforge_engine_NativeDiscordBridge_nativeGetConnectedUser(JNIEnv* env, jobject, jlong appId) {
    return env->NewStringUTF(bridge().getConnectedUser(static_cast<uint64_t>(appId)).c_str());
}

JNIEXPORT jstring JNICALL
Java_phaindcrd_presenceforge_engine_NativeDiscordBridge_nativeClear(JNIEnv* env, jobject) {
    return env->NewStringUTF(bridge().clear().c_str());
}

JNIEXPORT void JNICALL
Java_phaindcrd_presenceforge_engine_NativeDiscordBridge_nativeShutdown(JNIEnv*, jobject) {
    bridge().shutdown();
}

} // extern "C"
