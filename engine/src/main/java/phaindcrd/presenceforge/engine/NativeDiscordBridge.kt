package phaindcrd.presenceforge.engine

internal object NativeDiscordBridge {
    val isLoaded: Boolean = if (BuildConfig.HAS_DISCORD_SDK) {
        runCatching { System.loadLibrary("presenceforge_engine"); true }.getOrDefault(false)
    } else false

    external fun nativeInit(appId: Long): String
    external fun nativeConnectWithToken(appId: Long, accessToken: String): String
    external fun nativeDisconnectToken(): String
    external fun nativeGetSdkStatus(): String
    external fun nativePublish(
        typeOrdinal: Int, name: String, details: String, detailsUrl: String, state: String, stateUrl: String,
        statusDisplayOrdinal: Int, startEpochSec: Long, endEpochSec: Long,
        largeImage: String, largeText: String, largeUrl: String,
        smallImage: String, smallText: String, smallUrl: String, inviteCoverImage: String,
        btn1Label: String, btn1Url: String, btn2Label: String, btn2Url: String,
        partyId: String, partyCur: Int, partyMax: Int, partyPrivacyOrdinal: Int,
        joinSecret: String, supportedPlatformsMask: Int
    ): String
    external fun nativeGetConnectedUser(appId: Long): String
    external fun nativeClear(): String
    external fun nativeShutdown()
}
