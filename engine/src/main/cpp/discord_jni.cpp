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
#include <vector>

namespace {

constexpr const char* kLogTag = "PresenceForgeJNI";

std::string jstringToStdString(JNIEnv* env, jstring value) {
    if (value == nullptr) return {};
    const jsize len = env->GetStringLength(value);
    if (len <= 0) return {};
    const jchar* chars = env->GetStringChars(value, nullptr);
    if (chars == nullptr) {
        if (env->ExceptionCheck()) env->ExceptionClear();
        return {};
    }
    std::string out;
    out.reserve(static_cast<size_t>(len));
    for (jsize i = 0; i < len; ++i) {
        uint32_t cp = static_cast<uint32_t>(chars[i]);
        if (cp >= 0xD800u && cp <= 0xDBFFu) {
            if (i + 1 < len) {
                const uint32_t low = static_cast<uint32_t>(chars[i + 1]);
                if (low >= 0xDC00u && low <= 0xDFFFu) {
                    cp = 0x10000u + (((cp - 0xD800u) << 10) | (low - 0xDC00u));
                    ++i;
                } else {
                    cp = 0xFFFDu;
                }
            } else {
                cp = 0xFFFDu;
            }
        } else if (cp >= 0xDC00u && cp <= 0xDFFFu) {
            cp = 0xFFFDu;
        }
        if (cp <= 0x7Fu) {
            out.push_back(static_cast<char>(cp));
        } else if (cp <= 0x7FFu) {
            out.push_back(static_cast<char>(0xC0u | (cp >> 6)));
            out.push_back(static_cast<char>(0x80u | (cp & 0x3Fu)));
        } else if (cp <= 0xFFFFu) {
            out.push_back(static_cast<char>(0xE0u | (cp >> 12)));
            out.push_back(static_cast<char>(0x80u | ((cp >> 6) & 0x3Fu)));
            out.push_back(static_cast<char>(0x80u | (cp & 0x3Fu)));
        } else {
            out.push_back(static_cast<char>(0xF0u | (cp >> 18)));
            out.push_back(static_cast<char>(0x80u | ((cp >> 12) & 0x3Fu)));
            out.push_back(static_cast<char>(0x80u | ((cp >> 6) & 0x3Fu)));
            out.push_back(static_cast<char>(0x80u | (cp & 0x3Fu)));
        }
    }
    env->ReleaseStringChars(value, chars);
    return out;
}

jstring stdStringToJstring(JNIEnv* env, const std::string& utf8) {
    std::vector<jchar> utf16;
    utf16.reserve(utf8.size());
    const size_t n = utf8.size();
    size_t i = 0;
    while (i < n) {
        const uint8_t b0 = static_cast<uint8_t>(utf8[i]);
        uint32_t cp = 0xFFFDu;
        if (b0 < 0x80u) {
            cp = b0;
            i += 1;
        } else if ((b0 & 0xE0u) == 0xC0u && i + 1 < n) {
            const uint8_t b1 = static_cast<uint8_t>(utf8[i + 1]);
            if ((b1 & 0xC0u) == 0x80u) {
                const uint32_t cand = ((b0 & 0x1Fu) << 6) | (b1 & 0x3Fu);
                if (cand >= 0x80u) {
                    cp = cand;
                    i += 2;
                } else {
                    i += 1;
                }
            } else {
                i += 1;
            }
        } else if ((b0 & 0xF0u) == 0xE0u && i + 2 < n) {
            const uint8_t b1 = static_cast<uint8_t>(utf8[i + 1]);
            const uint8_t b2 = static_cast<uint8_t>(utf8[i + 2]);
            if ((b1 & 0xC0u) == 0x80u && (b2 & 0xC0u) == 0x80u) {
                const uint32_t cand = ((b0 & 0x0Fu) << 12) | ((b1 & 0x3Fu) << 6) | (b2 & 0x3Fu);
                if (cand >= 0x800u && !(cand >= 0xD800u && cand <= 0xDFFFu)) {
                    cp = cand;
                    i += 3;
                } else {
                    i += 1;
                }
            } else {
                i += 1;
            }
        } else if ((b0 & 0xF8u) == 0xF0u && i + 3 < n) {
            const uint8_t b1 = static_cast<uint8_t>(utf8[i + 1]);
            const uint8_t b2 = static_cast<uint8_t>(utf8[i + 2]);
            const uint8_t b3 = static_cast<uint8_t>(utf8[i + 3]);
            if ((b1 & 0xC0u) == 0x80u && (b2 & 0xC0u) == 0x80u && (b3 & 0xC0u) == 0x80u) {
                const uint32_t cand = ((b0 & 0x07u) << 18) | ((b1 & 0x3Fu) << 12) |
                                      ((b2 & 0x3Fu) << 6) | (b3 & 0x3Fu);
                if (cand >= 0x10000u && cand <= 0x10FFFFu) {
                    cp = cand;
                    i += 4;
                } else {
                    i += 1;
                }
            } else {
                i += 1;
            }
        } else {
            i += 1;
        }
        if (cp <= 0xFFFFu) {
            utf16.push_back(static_cast<jchar>(cp));
        } else {
            const uint32_t u = cp - 0x10000u;
            utf16.push_back(static_cast<jchar>(0xD800u + (u >> 10)));
            utf16.push_back(static_cast<jchar>(0xDC00u + (u & 0x3FFu)));
        }
    }
    static constexpr jchar kEmpty = 0;
    return env->NewString(utf16.empty() ? &kEmpty : utf16.data(), static_cast<jsize>(utf16.size()));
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
    ~NativeBridgeState() {
        shutdown();
    }

    std::string init(uint64_t appId) {
        {
            std::lock_guard<std::mutex> lock(mutex_);
            if (!client_ || currentAppId_ != appId) {
                client_ = std::make_shared<discordpp::Client>();
#ifdef NDEBUG
                constexpr auto minSeverity = discordpp::LoggingSeverity::Warning;
#else
                constexpr auto minSeverity = discordpp::LoggingSeverity::Info;
#endif
                client_->AddLogCallback(
                    [](auto message, auto severity) {
                        __android_log_print(
                            ANDROID_LOG_INFO, kLogTag, "[SDK %d] %s",
                            static_cast<int>(severity), message.c_str()
                        );
                    },
                    minSeverity
                );
                currentAppId_ = appId;
            }
            client_->SetApplicationId(appId);
        }
        startPump();
        __android_log_print(ANDROID_LOG_INFO, kLogTag, "Initialized Discord Social SDK client");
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
        startPump();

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
        startPump();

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
                    const uint64_t rawId = user->Id();
                    const std::string userId = rawId > 0 ? std::to_string(rawId) : "";
                    const std::string avatarUrl = sanitizePipe(
                        user->AvatarUrl(
                            discordpp::UserHandle::AvatarType::Gif,
                            discordpp::UserHandle::AvatarType::Png
                        )
                    );
                    if (!username.empty() || !displayName.empty()) {
                        promise->set_value(
                            "USER|" + displayName + "|" + username + "|" + userId + "|" + avatarUrl
                        );
                        return;
                    }
                }
                const std::string reason = sanitizePipe(result.Successful() ? "No user returned" : result.ToString());
                __android_log_print(ANDROID_LOG_WARN, kLogTag, "GetDiscordClientConnectedUser unavailable: %s", reason.c_str());
                promise->set_value("NONE|" + reason);
            }
        );

        if (future.wait_for(std::chrono::seconds(4)) == std::future_status::timeout) {
            if (!settled->exchange(true)) {
                __android_log_print(ANDROID_LOG_WARN, kLogTag, "GetDiscordClientConnectedUser timed out after 4s");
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
        if (!localClient) {
            stopPump();
            return "OK|Already cleared";
        }
        localClient->ClearRichPresence();
        // Give the SDK one callback drain pass before pausing the background pump thread.
        std::this_thread::sleep_for(std::chrono::milliseconds(32));
        stopPump();
        return "OK|Cleared";
    }

    void shutdown() {
        stopPump();
        std::lock_guard<std::mutex> lock(mutex_);
        client_.reset();
        currentAppId_ = 0;
    }

private:
    void startPump() {
        std::lock_guard<std::mutex> tlock(threadMutex_);
        if (pumping_.exchange(true)) return;
        callbackThread_ = std::thread([this]() {
            while (pumping_.load()) {
                discordpp::RunCallbacks();
                std::this_thread::sleep_for(std::chrono::milliseconds(16));
            }
        });
    }

    void stopPump() {
        std::lock_guard<std::mutex> tlock(threadMutex_);
        pumping_.store(false);
        if (callbackThread_.joinable()) {
            callbackThread_.join();
        }
    }

    std::mutex mutex_;
    std::mutex threadMutex_;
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
        ss << "OK|" << sanitizePipe(o.message);
    } else {
        ss << "ERR|" << o.errorCode << "|" << o.errorType << "|"
           << (o.retryable ? 1 : 0) << "|" << o.retryAfterSec << "|" << sanitizePipe(o.message);
    }
    return ss.str();
}

} // namespace

extern "C" {

JNIEXPORT jstring JNICALL
Java_phaindcrd_presenceforge_engine_NativeDiscordBridge_nativeInit(JNIEnv* env, jobject, jlong appId) {
    if (appId <= 0) {
        return stdStringToJstring(env, "ERR|-1|3|0|0|Invalid application ID");
    }
    try {
        return stdStringToJstring(env, bridge().init(static_cast<uint64_t>(appId)));
    } catch (const std::exception& e) {
        return stdStringToJstring(env, "ERR|-1|3|0|0|" + sanitizePipe(e.what()));
    } catch (...) {
        return stdStringToJstring(env, "ERR|-1|3|0|0|Unexpected native init error");
    }
}

JNIEXPORT jstring JNICALL
Java_phaindcrd_presenceforge_engine_NativeDiscordBridge_nativePublish(
    JNIEnv* env, jobject, jint typeOrdinal, jstring name, jstring details, jstring detailsUrl,
    jstring state, jstring stateUrl, jint statusDisplayOrdinal, jlong startEpochSec, jlong endEpochSec,
    jstring largeImage, jstring largeText, jstring largeUrl, jstring smallImage, jstring smallText,
    jstring smallUrl, jstring inviteCoverImage, jstring btn1Label, jstring btn1Url,
    jstring btn2Label, jstring btn2Url, jstring partyId, jint partyCur, jint partyMax, jint partyPrivacyOrdinal
) {
    try {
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
            if (!sLargeImage.empty()) {
                assets.SetLargeImage(sLargeImage);
                if (!sLargeText.empty()) assets.SetLargeText(sLargeText);
                if (!sLargeUrl.empty()) assets.SetLargeUrl(sLargeUrl);
            }
            if (!sSmallImage.empty()) {
                assets.SetSmallImage(sSmallImage);
                if (!sSmallText.empty()) assets.SetSmallText(sSmallText);
                if (!sSmallUrl.empty()) assets.SetSmallUrl(sSmallUrl);
            }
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

        return stdStringToJstring(env, encodeOutcome(bridge().publish(activity)));
    } catch (const std::exception& e) {
        return stdStringToJstring(env, "ERR|-1|3|0|0|" + sanitizePipe(e.what()));
    } catch (...) {
        return stdStringToJstring(env, "ERR|-1|3|0|0|Unexpected native publish error");
    }
}

JNIEXPORT jstring JNICALL
Java_phaindcrd_presenceforge_engine_NativeDiscordBridge_nativeGetConnectedUser(JNIEnv* env, jobject, jlong appId) {
    if (appId <= 0) {
        return stdStringToJstring(env, "NONE|Invalid application ID");
    }
    try {
        return stdStringToJstring(env, bridge().getConnectedUser(static_cast<uint64_t>(appId)));
    } catch (const std::exception& e) {
        return stdStringToJstring(env, "NONE|" + sanitizePipe(e.what()));
    } catch (...) {
        return stdStringToJstring(env, "NONE|Unexpected native user lookup error");
    }
}

JNIEXPORT jstring JNICALL
Java_phaindcrd_presenceforge_engine_NativeDiscordBridge_nativeClear(JNIEnv* env, jobject) {
    try {
        return stdStringToJstring(env, bridge().clear());
    } catch (const std::exception& e) {
        return stdStringToJstring(env, "ERR|-1|3|0|0|" + sanitizePipe(e.what()));
    } catch (...) {
        return stdStringToJstring(env, "ERR|-1|3|0|0|Unexpected native clear error");
    }
}

JNIEXPORT void JNICALL
Java_phaindcrd_presenceforge_engine_NativeDiscordBridge_nativeShutdown(JNIEnv*, jobject) {
    try {
        bridge().shutdown();
    } catch (...) {
    }
}

} // extern "C"
