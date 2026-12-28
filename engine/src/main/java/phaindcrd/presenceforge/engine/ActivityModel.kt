package phaindcrd.presenceforge.engine

import kotlinx.serialization.Serializable

@Serializable
enum class ActivityType(val sdkOrdinal: Int, val label: String, val experimental: Boolean = false) {
    PLAYING(0, "Playing"),
    STREAMING(1, "Streaming", experimental = true),
    LISTENING(2, "Listening"),
    WATCHING(3, "Watching"),
    CUSTOM_STATUS(4, "Custom", experimental = true),
    COMPETING(5, "Competing"),
    HANG_STATUS(6, "Hang", experimental = true)
}

@Serializable
enum class StatusDisplay(val sdkOrdinal: Int, val label: String) {
    NAME(0, "Name"),
    STATE(1, "State"),
    DETAILS(2, "Details")
}

@Serializable
enum class PartyPrivacy(val sdkOrdinal: Int, val label: String) {
    PRIVATE(0, "Private"),
    PUBLIC(1, "Public")
}

@Serializable
enum class TimeMode(val label: String) {
    NONE("None"),
    COUNT_UP_NOW("Elapsed (now)"),
    COUNT_UP_PAST("Elapsed (custom past)"),
    COUNTDOWN_DURATION("Countdown (duration)"),
    COUNTDOWN_EXACT("Countdown (epoch)"),
    LOOPING("Looping timer"),
    START_AND_END("Start + End (progress)")
}

@Serializable
data class ActivityButtonModel(val label: String = "", val url: String = "")

@Serializable
data class ActivityModel(
    val type: ActivityType = ActivityType.PLAYING,
    val name: String = "",
    val details: String = "",
    val detailsUrl: String = "",
    val state: String = "",
    val stateUrl: String = "",
    val statusDisplay: StatusDisplay = StatusDisplay.NAME,
    val timeMode: TimeMode = TimeMode.NONE,
    val startEpoch: Long? = null,
    val endEpoch: Long? = null,
    val durationSec: Long? = null,
    val largeImage: String = "",
    val largeText: String = "",
    val largeUrl: String = "",
    val smallImage: String = "",
    val smallText: String = "",
    val smallUrl: String = "",
    val inviteCoverImage: String = "",
    val buttons: List<ActivityButtonModel> = emptyList(),
    val partyId: String = "",
    val partyCur: Int? = null,
    val partyMax: Int? = null,
    val partyPrivacy: PartyPrivacy = PartyPrivacy.PRIVATE,
    // Deep RP customization fields (optional, backwards-compatible defaults)
    val joinSecret: String = "",
    val supportedPlatformsMask: Int = DEFAULT_SUPPORTED_PLATFORMS_MASK,
    // Legacy optional fields kept for backward-compatible preset deserialization
    val streamUrl: String = "",
    val hangMood: String = ""
) {
    companion object {
        const val PLATFORM_DESKTOP = 1 shl 0
        const val PLATFORM_IOS = 1 shl 1
        const val PLATFORM_ANDROID = 1 shl 2
        const val DEFAULT_SUPPORTED_PLATFORMS_MASK = PLATFORM_DESKTOP or PLATFORM_IOS or PLATFORM_ANDROID
    }
}
