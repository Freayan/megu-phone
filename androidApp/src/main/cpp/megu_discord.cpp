// A very small bridge between the app and the Discord Social SDK (Rich Presence only).
// Every function catches C++ exceptions: nothing may escape into the Java side.
#include <jni.h>
#include <android/log.h>

#include <atomic>
#include <memory>
#include <mutex>
#include <string>
#include <vector>

// The SDK's C++ wrapper keeps its function bodies behind this macro: define it in exactly one file.
#define DISCORDPP_IMPLEMENTATION
#include "discordpp.h"

#define LOG_TAG "MeguDiscord"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

std::unique_ptr<discordpp::Client> g_client;

// The answer of the last UpdateRichPresence call. Empty while it is still pending.
std::mutex g_resultLock;
std::string g_result;

// -1 = not known yet, 0 = Discord app missing, 1 = installed.
std::atomic<int> g_installed{-1};

// Sign-in. g_auth is the answer of the running login / token call:
//   "pending", "token\n<access>\n<refresh>\n<seconds>", or "error\n<message>".
std::mutex g_authLock;
std::string g_auth = "pending";
std::string g_verifier;

// The connection to Discord (only used once the user is signed in).
std::atomic<int> g_status{0};  // discordpp::Client::Status: 3 = Ready
std::atomic<int> g_error{0};
std::atomic<int> g_errorDetail{0};
std::string g_connectNote;  // guarded by g_authLock

void setAuth(const std::string& value) {
    std::lock_guard<std::mutex> lock(g_authLock);
    g_auth = value;
}

std::string getAuth() {
    std::lock_guard<std::mutex> lock(g_authLock);
    return g_auth;
}

void setConnectNote(const std::string& value) {
    std::lock_guard<std::mutex> lock(g_authLock);
    g_connectNote = value;
}

std::string errorText(const discordpp::ClientResult& result, const char* fallback) {
    std::string text = result.Error();
    if (text.empty()) text = result.ToString();
    return text.empty() ? std::string(fallback) : text;
}

void setResult(const std::string& value) {
    std::lock_guard<std::mutex> lock(g_resultLock);
    g_result = value;
}

std::string getResult() {
    std::lock_guard<std::mutex> lock(g_resultLock);
    return g_result;
}

// Text always travels as UTF-8 byte arrays (JNI's own string encoding is not real UTF-8).
std::string toStd(JNIEnv* env, jbyteArray bytes) {
    if (bytes == nullptr) return std::string();
    jsize length = env->GetArrayLength(bytes);
    std::vector<char> buffer(static_cast<size_t>(length));
    if (length > 0) {
        env->GetByteArrayRegion(bytes, 0, length, reinterpret_cast<jbyte*>(buffer.data()));
    }
    return std::string(buffer.begin(), buffer.end());
}

jbyteArray toJava(JNIEnv* env, const std::string& text) {
    jbyteArray out = env->NewByteArray(static_cast<jsize>(text.size()));
    if (out != nullptr && !text.empty()) {
        env->SetByteArrayRegion(out, 0, static_cast<jsize>(text.size()),
                                reinterpret_cast<const jbyte*>(text.data()));
    }
    return out;
}

}  // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_megu_phone_discord_DiscordBridge_nativeInit(JNIEnv*, jclass, jlong appId) {
    try {
        if (!g_client) {
            g_client = std::make_unique<discordpp::Client>();
            g_client->SetStatusChangedCallback(
                [](discordpp::Client::Status status, discordpp::Client::Error error,
                   int32_t detail) {
                    g_status = static_cast<int>(status);
                    g_error = static_cast<int>(error);
                    g_errorDetail = detail;
                });
        }
        g_client->SetApplicationId(static_cast<uint64_t>(appId));
        return JNI_TRUE;
    } catch (const std::exception& e) {
        LOGE("init failed: %s", e.what());
    } catch (...) {
        LOGE("init failed");
    }
    return JNI_FALSE;
}

// type: 0 Playing, 2 Listening, 3 Watching, 5 Competing. statusDisplay: 0 Name, 1 State,
// 2 Details, -1 leave to Discord. startMs / endMs: 0 = not set. image: the large picture as a
// web address (1 to 300 characters), null or empty = none. buttonLabel / buttonUrl: one custom
// button, only added when both are filled in.
JNIEXPORT jboolean JNICALL
Java_com_megu_phone_discord_DiscordBridge_nativeUpdate(
    JNIEnv* env, jclass, jint type, jbyteArray name, jbyteArray details, jbyteArray state,
    jlong startMs, jlong endMs, jint statusDisplay, jbyteArray image,
    jbyteArray buttonLabel, jbyteArray buttonUrl) {
    try {
        if (!g_client) return JNI_FALSE;
        discordpp::Activity activity;
        activity.SetType(static_cast<discordpp::ActivityTypes>(type));
        activity.SetName(toStd(env, name));
        std::string detailsText = toStd(env, details);
        std::string stateText = toStd(env, state);
        if (!detailsText.empty()) activity.SetDetails(detailsText);
        if (!stateText.empty()) activity.SetState(stateText);
        std::string imageText = toStd(env, image);
        if (!imageText.empty()) {
            discordpp::ActivityAssets assets;
            assets.SetLargeImage(imageText);
            activity.SetAssets(assets);
        }
        std::string buttonLabelText = toStd(env, buttonLabel);
        std::string buttonUrlText = toStd(env, buttonUrl);
        if (!buttonLabelText.empty() && !buttonUrlText.empty()) {
            discordpp::ActivityButton button;
            button.SetLabel(buttonLabelText);
            button.SetUrl(buttonUrlText);
            activity.AddButton(button);
        }
        if (statusDisplay >= 0) {
            activity.SetStatusDisplayType(static_cast<discordpp::StatusDisplayTypes>(statusDisplay));
        }
        if (startMs > 0) {
            discordpp::ActivityTimestamps timestamps;
            timestamps.SetStart(static_cast<uint64_t>(startMs));
            if (endMs > 0) timestamps.SetEnd(static_cast<uint64_t>(endMs));
            activity.SetTimestamps(timestamps);
        }
        setResult("");
        g_client->UpdateRichPresence(activity, [](discordpp::ClientResult result) {
            if (result.Successful()) {
                setResult("ok");
            } else {
                std::string error = result.Error();
                if (error.empty()) error = result.ToString();
                setResult(error.empty() ? std::string("Discord refused the status.") : error);
            }
        });
        return JNI_TRUE;
    } catch (const std::exception& e) {
        LOGE("update failed: %s", e.what());
    } catch (...) {
        LOGE("update failed");
    }
    return JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_megu_phone_discord_DiscordBridge_nativeClear(JNIEnv*, jclass) {
    try {
        if (!g_client) return JNI_FALSE;
        g_client->ClearRichPresence();
        return JNI_TRUE;
    } catch (...) {
        LOGE("clear failed");
    }
    return JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_megu_phone_discord_DiscordBridge_nativeCheckInstalled(JNIEnv*, jclass) {
    try {
        if (!g_client) return;
        g_installed = -1;
        g_client->IsDiscordAppInstalled([](bool installed) { g_installed = installed ? 1 : 0; });
    } catch (...) {
        LOGE("installed check failed");
    }
}

JNIEXPORT jint JNICALL
Java_com_megu_phone_discord_DiscordBridge_nativeInstalled(JNIEnv*, jclass) {
    return static_cast<jint>(g_installed.load());
}

// ---- Sign in with Discord (OAuth2, through the browser) --------------------------------------

// Opens Discord's login page. The answer arrives through nativeAuthPoll.
JNIEXPORT jboolean JNICALL
Java_com_megu_phone_discord_DiscordBridge_nativeLoginStart(JNIEnv*, jclass, jlong appId) {
    try {
        if (!g_client) return JNI_FALSE;
        setAuth("pending");
        discordpp::AuthorizationCodeVerifier verifier = g_client->CreateAuthorizationCodeVerifier();
        {
            std::lock_guard<std::mutex> lock(g_authLock);
            g_verifier = verifier.Verifier();
        }
        const uint64_t id = static_cast<uint64_t>(appId);
        discordpp::AuthorizationArgs args;
        args.SetClientId(id);
        // Only the basic scopes: who you are and your presence. Nothing about friends or chat.
        args.SetScopes(discordpp::Client::GetDefaultPresenceScopes());
        args.SetCodeChallenge(verifier.Challenge());
        g_client->Authorize(args, [id](discordpp::ClientResult result, std::string code,
                                       std::string redirectUri) {
            if (!result.Successful()) {
                setAuth("error\n" + errorText(result, "The Discord login was cancelled."));
                return;
            }
            std::string verifierCopy;
            {
                std::lock_guard<std::mutex> lock(g_authLock);
                verifierCopy = g_verifier;
            }
            g_client->GetToken(
                id, code, verifierCopy, redirectUri,
                [](discordpp::ClientResult result2, std::string accessToken,
                   std::string refreshToken, discordpp::AuthorizationTokenType, int32_t expiresIn,
                   std::string) {
                    if (!result2.Successful()) {
                        setAuth("error\n" + errorText(result2, "Discord refused the login."));
                        return;
                    }
                    setAuth("token\n" + accessToken + "\n" + refreshToken + "\n" +
                            std::to_string(expiresIn));
                });
        });
        return JNI_TRUE;
    } catch (const std::exception& e) {
        LOGE("login failed: %s", e.what());
    } catch (...) {
        LOGE("login failed");
    }
    return JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_megu_phone_discord_DiscordBridge_nativeLoginAbort(JNIEnv*, jclass) {
    try {
        if (g_client) g_client->AbortAuthorize();
        setAuth("error\nThe Discord login was cancelled.");
    } catch (...) {
        LOGE("abort failed");
    }
}

JNIEXPORT jbyteArray JNICALL
Java_com_megu_phone_discord_DiscordBridge_nativeAuthPoll(JNIEnv* env, jclass) {
    try {
        return toJava(env, getAuth());
    } catch (...) {
        return nullptr;
    }
}

// Swaps a refresh token for new tokens. The answer arrives through nativeAuthPoll.
JNIEXPORT jboolean JNICALL
Java_com_megu_phone_discord_DiscordBridge_nativeRefresh(JNIEnv* env, jclass, jlong appId,
                                                        jbyteArray refreshToken) {
    try {
        if (!g_client) return JNI_FALSE;
        setAuth("pending");
        g_client->RefreshToken(
            static_cast<uint64_t>(appId), toStd(env, refreshToken),
            [](discordpp::ClientResult result, std::string accessToken, std::string refresh,
               discordpp::AuthorizationTokenType, int32_t expiresIn, std::string) {
                if (!result.Successful()) {
                    setAuth("error\n" + errorText(result, "Discord refused the login."));
                    return;
                }
                setAuth("token\n" + accessToken + "\n" + refresh + "\n" +
                        std::to_string(expiresIn));
            });
        return JNI_TRUE;
    } catch (...) {
        LOGE("refresh failed");
    }
    return JNI_FALSE;
}

// Tells Discord to forget the login (log out). Best effort; nobody waits for the answer.
JNIEXPORT jboolean JNICALL
Java_com_megu_phone_discord_DiscordBridge_nativeRevoke(JNIEnv* env, jclass, jlong appId,
                                                       jbyteArray token) {
    try {
        if (!g_client) return JNI_FALSE;
        g_client->RevokeToken(static_cast<uint64_t>(appId), toStd(env, token),
                              [](discordpp::ClientResult) {});
        return JNI_TRUE;
    } catch (...) {
        LOGE("revoke failed");
    }
    return JNI_FALSE;
}

// ---- The connection to Discord (needs a login) -----------------------------------------------

// Gives the SDK the access token, then connects. Watch nativeStatus until it is 3 (Ready).
JNIEXPORT jboolean JNICALL
Java_com_megu_phone_discord_DiscordBridge_nativeConnect(JNIEnv* env, jclass,
                                                        jbyteArray accessToken) {
    try {
        if (!g_client) return JNI_FALSE;
        setConnectNote("");
        g_error = 0;
        g_errorDetail = 0;
        g_client->UpdateToken(discordpp::AuthorizationTokenType::Bearer, toStd(env, accessToken),
                              [](discordpp::ClientResult result) {
                                  if (result.Successful()) {
                                      g_client->Connect();
                                  } else {
                                      setConnectNote(
                                          errorText(result, "Discord didn't accept the login."));
                                  }
                              });
        return JNI_TRUE;
    } catch (...) {
        LOGE("connect failed");
    }
    return JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_megu_phone_discord_DiscordBridge_nativeDisconnect(JNIEnv*, jclass) {
    try {
        if (g_client) g_client->Disconnect();
    } catch (...) {
        LOGE("disconnect failed");
    }
}

// 0 Disconnected, 1 Connecting, 2 Connected, 3 Ready, 4 Reconnecting, 5 Disconnecting, 6 HttpWait.
JNIEXPORT jint JNICALL
Java_com_megu_phone_discord_DiscordBridge_nativeStatus(JNIEnv*, jclass) {
    return static_cast<jint>(g_status.load());
}

// "<error code>\n<detail>\n<note>": the last connection problem, if any.
JNIEXPORT jbyteArray JNICALL
Java_com_megu_phone_discord_DiscordBridge_nativeStatusInfo(JNIEnv* env, jclass) {
    try {
        std::string note;
        {
            std::lock_guard<std::mutex> lock(g_authLock);
            note = g_connectNote;
        }
        return toJava(env, std::to_string(g_error.load()) + "\n" +
                               std::to_string(g_errorDetail.load()) + "\n" + note);
    } catch (...) {
        return nullptr;
    }
}

// "<id>\n<username>\n<display name>\n<avatar address>" once connected, otherwise null.
JNIEXPORT jbyteArray JNICALL
Java_com_megu_phone_discord_DiscordBridge_nativeProfile(JNIEnv* env, jclass) {
    try {
        if (!g_client) return nullptr;
        if (g_client->GetStatus() != discordpp::Client::Status::Ready) return nullptr;
        std::optional<discordpp::UserHandle> user = g_client->GetCurrentUserV2();
        if (!user.has_value()) return nullptr;
        std::string avatar = user->AvatarUrl(discordpp::UserHandle::AvatarType::Png,
                                             discordpp::UserHandle::AvatarType::Png);
        return toJava(env, std::to_string(user->Id()) + "\n" + user->Username() + "\n" +
                               user->DisplayName() + "\n" + avatar);
    } catch (...) {
        return nullptr;
    }
}

// The SDK only reports back while this is called now and then.
JNIEXPORT void JNICALL
Java_com_megu_phone_discord_DiscordBridge_nativePump(JNIEnv*, jclass) {
    try {
        discordpp::RunCallbacks();
    } catch (...) {
        LOGE("callbacks failed");
    }
}

JNIEXPORT jbyteArray JNICALL
Java_com_megu_phone_discord_DiscordBridge_nativeResult(JNIEnv* env, jclass) {
    try {
        return toJava(env, getResult());
    } catch (...) {
        return nullptr;
    }
}

}  // extern "C"
