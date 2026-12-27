package phaindcrd.presenceforge.domain

import androidx.compose.runtime.Immutable
import phaindcrd.presenceforge.engine.ActivityModel
import phaindcrd.presenceforge.engine.ActivityType
import phaindcrd.presenceforge.engine.BuiltInArtworkUrlResolver
import phaindcrd.presenceforge.engine.DiscordAssetSanitizer
import java.util.Locale

object DiscordLimits {
    // UNVERIFIED: discordpp::Activity::Name() does not publish an explicit max length in Doxygen
    const val NAME_MAX = 128

    // Verified from discordpp::Activity, ActivityAssets, and Gateway Events docs:
    const val DETAILS_MIN = 2
    const val DETAILS_MAX = 128
    const val STATE_MIN = 2
    const val STATE_MAX = 128
    const val FIELD_URL_MIN = 2
    const val FIELD_URL_MAX = 256
    const val ASSET_KEY_MIN = 1
    const val ASSET_KEY_MAX = 300
    const val ASSET_TEXT_MIN = 2
    const val ASSET_TEXT_MAX = 128
    const val ASSET_URL_MIN = 1
    const val ASSET_URL_MAX = 256
    const val BUTTON_LABEL_MIN = 1
    const val BUTTON_LABEL_MAX = 32
    const val BUTTON_URL_MIN = 1
    const val BUTTON_URL_MAX = 512
    const val MAX_BUTTONS = 2
}

@Immutable
data class ValidationResult(
    val errors: List<String> = emptyList(),
    val warnings: List<String> = emptyList()
) {
    val isValid: Boolean get() = errors.isEmpty()
}

object ActivityValidator {
    private val blockedImpersonationRegex = Regex(
        pattern = """\b(discord(\s+(staff|admin|mod|moderator|support|system|official|nitro|security|team))?|nitro\s*(gift|free|drop|official)|system\s*message|clyde)\b""",
        option = RegexOption.IGNORE_CASE
    )
    private val brandWarningTerms = listOf(
        "valorant", "league of legends", "minecraft", "genshin impact",
        "fortnite", "roblox", "counter-strike", "spotify", "steam",
        "playstation", "xbox", "nintendo", "youtube", "netflix"
    )

    fun validate(a: ActivityModel, registeredPortalKeys: Set<String> = emptySet()): ValidationResult {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        val normalizedPortalKeys = registeredPortalKeys.mapTo(HashSet()) { it.trim().lowercase(Locale.ROOT) }

        val combined = listOf(a.name, a.details, a.state).joinToString(" ")
        if (blockedImpersonationRegex.containsMatchIn(combined)) {
            errors += "Blocked by impersonation guard: cannot imitate Discord, Nitro, staff, or system messages."
        } else {
            val lowerName = a.name.lowercase(Locale.ROOT)
            val brand = brandWarningTerms.firstOrNull { lowerName.contains(it) }
            if (brand != null) {
                warnings += "Note: \"$brand\" is a well-known brand/game name. Avoid misleading friends."
            }
        }

        when (a.type) {
            ActivityType.STREAMING -> warnings += "Streaming is limited in Discord Social SDK: discordpp::Activity has no top-level stream_url field, so Discord may not show a purple Streaming badge."
            ActivityType.CUSTOM_STATUS -> warnings += "CustomStatus over Rich Presence RPC is not the same as Discord's account Custom Status and may be ignored or shown as a regular activity."
            ActivityType.HANG_STATUS -> warnings += "HangStatus over Rich Presence RPC is not the same as Discord's Voice Channel Hang Status and may be ignored or coerced by Discord."
            else -> Unit
        }

        if (a.name.length > DiscordLimits.NAME_MAX) {
            errors += "Name exceeds ${DiscordLimits.NAME_MAX} chars."
        }
        checkRange("Details", a.details, DiscordLimits.DETAILS_MIN, DiscordLimits.DETAILS_MAX, errors)
        checkUrl("Details URL", a.detailsUrl, DiscordLimits.FIELD_URL_MIN, DiscordLimits.FIELD_URL_MAX, errors)
        checkRange("State", a.state, DiscordLimits.STATE_MIN, DiscordLimits.STATE_MAX, errors)
        checkUrl("State URL", a.stateUrl, DiscordLimits.FIELD_URL_MIN, DiscordLimits.FIELD_URL_MAX, errors)

        checkAsset("Large Image", a.largeImage, normalizedPortalKeys, errors, warnings)
        checkRange("Large Tooltip", a.largeText, DiscordLimits.ASSET_TEXT_MIN, DiscordLimits.ASSET_TEXT_MAX, errors)
        checkUrl("Large Image URL", a.largeUrl, DiscordLimits.ASSET_URL_MIN, DiscordLimits.ASSET_URL_MAX, errors)

        checkAsset("Small Image", a.smallImage, normalizedPortalKeys, errors, warnings)
        checkRange("Small Tooltip", a.smallText, DiscordLimits.ASSET_TEXT_MIN, DiscordLimits.ASSET_TEXT_MAX, errors)
        checkUrl("Small Image URL", a.smallUrl, DiscordLimits.ASSET_URL_MIN, DiscordLimits.ASSET_URL_MAX, errors)

        checkAsset("Invite Cover Image", a.inviteCoverImage, normalizedPortalKeys, errors, warnings)

        if (a.buttons.size > DiscordLimits.MAX_BUTTONS) {
            errors += "Maximum ${DiscordLimits.MAX_BUTTONS} buttons allowed."
        }
        a.buttons.take(DiscordLimits.MAX_BUTTONS).forEachIndexed { idx, btn ->
            val n = idx + 1
            val hasLabel = btn.label.isNotBlank()
            val hasUrl = btn.url.isNotBlank()
            if (hasLabel xor hasUrl) {
                errors += "Button $n needs both a label and a URL."
            } else if (hasLabel) {
                if (btn.label.length !in DiscordLimits.BUTTON_LABEL_MIN..DiscordLimits.BUTTON_LABEL_MAX) {
                    errors += "Button $n label must be 1-${DiscordLimits.BUTTON_LABEL_MAX} chars."
                }
                checkUrl("Button $n URL", btn.url, DiscordLimits.BUTTON_URL_MIN, DiscordLimits.BUTTON_URL_MAX, errors)
            }
        }

        if (a.partyCur != null || a.partyMax != null) {
            val cur = a.partyCur ?: 0
            val max = a.partyMax ?: 0
            if (cur < 1 || max < cur) {
                errors += "Party size requires Current >= 1 and Max >= Current."
            }
        }

        if (a.partyId.length > DiscordLimits.NAME_MAX) {
            errors += "Party ID exceeds ${DiscordLimits.NAME_MAX} chars."
        }

        val startEpoch = a.startEpoch
        val endEpoch = a.endEpoch
        if ((startEpoch != null && startEpoch < 0L) || (endEpoch != null && endEpoch < 0L)) {
            errors += "Timestamps cannot be negative."
        }
        if (startEpoch != null && endEpoch != null && endEpoch < startEpoch) {
            errors += "End timestamp must be greater than or equal to Start timestamp."
        }

        return ValidationResult(errors, warnings)
    }

    private fun checkAsset(
        label: String,
        v: String,
        normalizedPortalKeys: Set<String>,
        errors: MutableList<String>,
        warnings: MutableList<String>
    ) {
        if (v.isEmpty()) return
        checkRange(label, v, DiscordLimits.ASSET_KEY_MIN, DiscordLimits.ASSET_KEY_MAX, errors)
        val trimmed = v.trim()
        val lower = trimmed.lowercase(Locale.ROOT)
        if (DiscordAssetSanitizer.isLocalAndroidPath(trimmed)) {
            warnings += "$label is a local device image (shown in Local Preview only; upload it to Discord Developer Portal or an https:// host for Discord to display it)."
            return
        }
        val isUrl = lower.startsWith("https://") || lower.startsWith("http://")
        val isKnownPublicArtwork = !isUrl && BuiltInArtworkUrlResolver.isKnownPublicArtworkKey(lower)
        if (isKnownPublicArtwork) {
            // Built-in template PNG keys and validated manifest artwork keys map to public GitHub Pages HTTPS URLs at SDK publish time.
            return
        }
        if (!isUrl && TemplateArtworkResolver.isBundledTemplateKey(lower) && lower !in normalizedPortalKeys) {
            warnings += "$label uses built-in template key \"$lower\" (local preview only unless uploaded to your Discord Developer Portal Art Assets or replaced with an https:// URL)."
        }
        if (!isUrl && trimmed.any { it.isUpperCase() }) {
            warnings += "$label asset key contains uppercase letters – Discord Developer Portal auto-lowercases uploaded asset keys."
        }
        if (lower.startsWith("http://")) {
            warnings += "$label uses http://; prefer https:// for reliable Discord media proxy loading."
        }
        if (isUrl && (trimmed.any { it.isWhitespace() || it.isISOControl() } || trimmed.substringAfter("://").isBlank())) {
            errors += "$label URL is malformed."
        } else if (lower.startsWith("https://") && !DiscordAssetSanitizer.isSafeExternalHttpsUrl(trimmed)) {
            errors += "$label URL must be a valid public https:// URL without credentials or local addresses."
        }
    }

    private fun checkRange(label: String, v: String, min: Int, max: Int, out: MutableList<String>) {
        if (v.isEmpty()) return
        if (v.isBlank()) {
            out += "$label cannot be blank spaces."
            return
        }
        if (v.length !in min..max) {
            out += "$label must be $min-$max chars (now ${v.length})."
        }
    }

    private fun checkUrl(label: String, v: String, min: Int, max: Int, out: MutableList<String>) {
        if (v.isEmpty()) return
        val trimmed = v.trim()
        val lower = trimmed.lowercase(Locale.ROOT)
        if (trimmed.length !in min..max) out += "$label must be $min-$max chars."
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) {
            out += "$label must start with https:// or http://."
        } else if (trimmed.any { it.isWhitespace() || it.isISOControl() } || trimmed.substringAfter("://").isBlank()) {
            out += "$label is not a valid URL."
        }
    }
}
