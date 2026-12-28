package phaindcrd.presenceforge.engine

import org.junit.Assert.*
import org.junit.Test

class DiscordSocialSdkEngineTest {

    @Test
    fun parseNativeResultPrioritizesRpcTimeoutBeforeRateLimited() {
        val rpcWithRetryAfter = DiscordSocialSdkEngine.parseNativeResult("ERR|-2|9|1|2.5|RPC timeout")
        assertTrue(rpcWithRetryAfter is EngineResult.Failure)
        val fail = rpcWithRetryAfter as EngineResult.Failure
        assertEquals(EngineErrorKind.RPC_TIMEOUT_OR_DISCONNECTED, fail.kind)
        assertTrue(fail.retryable)
        assertEquals(2.5f, fail.retryAfterSec, 0.001f)

        val validation = DiscordSocialSdkEngine.parseNativeResult("ERR|100|6|0|0|Invalid details")
        assertEquals(EngineErrorKind.VALIDATION_ERROR, (validation as EngineResult.Failure).kind)

        val rateLimited = DiscordSocialSdkEngine.parseNativeResult("ERR|429|3|1|5.0|Slow down")
        assertEquals(EngineErrorKind.RATE_LIMITED, (rateLimited as EngineResult.Failure).kind)

        val genericErr = DiscordSocialSdkEngine.parseNativeResult("ERR|500|1|0|0|Internal failure")
        assertEquals(EngineErrorKind.SDK_ERROR, (genericErr as EngineResult.Failure).kind)

        val ok = DiscordSocialSdkEngine.parseNativeResult("OK|Activity published")
        assertEquals(EngineResult.Success("Activity published"), ok)
    }

    @Test
    fun resolveTimestampsPreservesAnchoredEpochsAcrossHeartbeatsAndClampsDuration() {
        val now = 2_000L

        assertEquals(0L to 0L, DiscordSocialSdkEngine.resolveTimestamps(ActivityModel(timeMode = TimeMode.NONE), now))

        // Anchored startEpoch on COUNT_UP_NOW must not reset to now on heartbeat
        val anchoredUp = ActivityModel(timeMode = TimeMode.COUNT_UP_NOW, startEpoch = 1_500L)
        assertEquals(1_500L to 0L, DiscordSocialSdkEngine.resolveTimestamps(anchoredUp, now))
        assertEquals(now to 0L, DiscordSocialSdkEngine.resolveTimestamps(ActivityModel(timeMode = TimeMode.COUNT_UP_NOW), now))

        // Anchored endEpoch on COUNTDOWN_DURATION must not reset to now + duration on heartbeat
        val anchoredDown = ActivityModel(timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 600L, endEpoch = 2_300L)
        assertEquals(0L to 2_300L, DiscordSocialSdkEngine.resolveTimestamps(anchoredDown, now))

        // Zero or negative durationSec clamps safely to >= 1s
        val zeroDur = ActivityModel(timeMode = TimeMode.COUNTDOWN_DURATION, durationSec = 0L)
        assertEquals(0L to (now + 1L), DiscordSocialSdkEngine.resolveTimestamps(zeroDur, now))

        val startAndEnd = ActivityModel(timeMode = TimeMode.START_AND_END, startEpoch = 1_000L, endEpoch = 1_600L)
        assertEquals(1_000L to 1_600L, DiscordSocialSdkEngine.resolveTimestamps(startAndEnd, now))
    }

    @Test
    fun parseConnectedUserHandlesUnicodeEmojiAndMalformedInputs() {
        val user = DiscordSocialSdkEngine.parseConnectedUser("USER|Phain 🔥|phaindcrd")
        assertNotNull(user)
        assertEquals("Phain 🔥", user!!.displayName)
        assertEquals("phaindcrd", user.username)
        assertEquals("", user.userId)
        assertEquals("", user.avatarUrl)

        val extended = DiscordSocialSdkEngine.parseConnectedUser(
            "USER|Yachiyo ☾|yachiyo_dev|123456789012345678|https://cdn.discordapp.com/avatars/123456789012345678/abc123.png"
        )
        assertNotNull(extended)
        assertEquals("Yachiyo ☾", extended!!.displayName)
        assertEquals("yachiyo_dev", extended.username)
        assertEquals("123456789012345678", extended.userId)
        assertEquals("ID 1234…5678", extended.shortIdLabel)
        assertEquals("https://cdn.discordapp.com/avatars/123456789012345678/abc123.png", extended.avatarUrl)

        // Unsafe avatar URLs or non-numeric IDs are stripped while keeping verified handle
        val unsafeAvatar = DiscordSocialSdkEngine.parseConnectedUser(
            "USER|Phain|phaindcrd|not-a-number|http://127.0.0.1/evil.png"
        )
        assertNotNull(unsafeAvatar)
        assertEquals("Phain (@phaindcrd)", unsafeAvatar!!.formattedLabel)
        assertEquals("", unsafeAvatar.userId)
        assertEquals("", unsafeAvatar.avatarUrl)

        val usernameOnly = DiscordSocialSdkEngine.parseConnectedUser("USER||onlyhandle")
        assertNotNull(usernameOnly)
        assertEquals("onlyhandle", usernameOnly!!.username)

        assertNull(DiscordSocialSdkEngine.parseConnectedUser("USER||"))
        assertNull(DiscordSocialSdkEngine.parseConnectedUser("NONE"))
        assertNull(DiscordSocialSdkEngine.parseConnectedUser("ERR|bad"))
    }
}
