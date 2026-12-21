package phaindcrd.presenceforge.domain

import phaindcrd.presenceforge.engine.ActivityModel
import java.text.SimpleDateFormat
import java.util.*

data class VariableContext(
    val batteryPct: Int = 100,
    val isCharging: Boolean = false,
    val foregroundApp: String = "",
    val track: String = "",
    val artist: String = ""
)

object TemplateEngine {
    private val tokenRegex = Regex("""\{([a-zA-Z0-9_:-]+)\}""")
    private val isoDateRegex = Regex("""^\d{4}-\d{2}-\d{2}$""")
    private const val MILLIS_PER_DAY = 86_400_000L

    fun resolveActivity(
        activity: ActivityModel,
        ctx: VariableContext,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): ActivityModel = activity.copy(
        name = resolveText(activity.name, ctx, nowMillis, timeZone).take(DiscordLimits.NAME_MAX),
        details = resolveText(activity.details, ctx, nowMillis, timeZone).take(DiscordLimits.DETAILS_MAX),
        state = resolveText(activity.state, ctx, nowMillis, timeZone).take(DiscordLimits.STATE_MAX),
        largeText = resolveText(activity.largeText, ctx, nowMillis, timeZone).take(DiscordLimits.ASSET_TEXT_MAX),
        smallText = resolveText(activity.smallText, ctx, nowMillis, timeZone).take(DiscordLimits.ASSET_TEXT_MAX)
    )

    fun resolveText(
        template: String,
        ctx: VariableContext,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        if (!template.contains('{')) return template
        val now = Date(nowMillis)
        val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).apply { this.timeZone = timeZone }.format(now)
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }.format(now)
        return tokenRegex.replace(template) { m ->
            val key = m.groupValues[1]
            when {
                key == "time" -> timeStr
                key == "date" -> dateStr
                key == "battery" -> "${ctx.batteryPct}%"
                key == "charging" -> if (ctx.isCharging) "Charging" else "Battery"
                key == "app" -> ctx.foregroundApp.ifBlank { "Phone" }
                key == "track" -> ctx.track.ifBlank { "No track" }
                key == "artist" -> ctx.artist.ifBlank { "Unknown artist" }
                key.startsWith("countdown:") -> countdown(key.removePrefix("countdown:"), nowMillis, timeZone)
                else -> m.value
            }
        }
    }

    private fun countdown(iso: String, nowMillis: Long, timeZone: TimeZone): String = runCatching {
        if (!isoDateRegex.matches(iso)) return "—"
        val utc = TimeZone.getTimeZone("UTC")
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            isLenient = false
            this.timeZone = utc
        }
        val targetDate = sdf.parse(iso) ?: return "—"
        val targetUtcDay = targetDate.time / MILLIS_PER_DAY

        val localNow = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val todayUtcCal = Calendar.getInstance(utc).apply {
            clear()
            set(
                localNow.get(Calendar.YEAR),
                localNow.get(Calendar.MONTH),
                localNow.get(Calendar.DAY_OF_MONTH),
                0,
                0,
                0
            )
        }
        val todayUtcDay = todayUtcCal.timeInMillis / MILLIS_PER_DAY
        val d = targetUtcDay - todayUtcDay
        when {
            d > 0L -> "${d}d left"
            d == 0L -> "Today"
            else -> "${-d}d ago"
        }
    }.getOrDefault("—")
}
