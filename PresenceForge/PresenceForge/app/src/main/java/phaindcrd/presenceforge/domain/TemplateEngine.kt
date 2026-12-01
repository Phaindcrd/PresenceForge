package phaindcrd.presenceforge.domain

import phaindcrd.presenceforge.engine.ActivityModel
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

data class VariableContext(
    val batteryPct: Int = 100,
    val isCharging: Boolean = false,
    val foregroundApp: String = "",
    val track: String = "",
    val artist: String = ""
)

object TemplateEngine {
    private val tokenRegex = Regex("""\{([a-zA-Z0-9_:-]+)\}""")

    fun resolveActivity(activity: ActivityModel, ctx: VariableContext): ActivityModel = activity.copy(
        name = resolveText(activity.name, ctx),
        details = resolveText(activity.details, ctx),
        state = resolveText(activity.state, ctx),
        largeText = resolveText(activity.largeText, ctx),
        smallText = resolveText(activity.smallText, ctx)
    )

    fun resolveText(template: String, ctx: VariableContext, nowMillis: Long = System.currentTimeMillis()): String {
        if (!template.contains('{')) return template
        val now = Date(nowMillis)
        val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(now)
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
                key.startsWith("countdown:") -> countdown(key.removePrefix("countdown:"), nowMillis)
                else -> m.value
            }
        }
    }

    private fun countdown(iso: String, nowMillis: Long): String = runCatching {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val target = sdf.parse(iso)?.time ?: return "—"
        val d = TimeUnit.MILLISECONDS.toDays(target - nowMillis)
        when { d > 0 -> "${d}d left"; d == 0L -> "Today"; else -> "${-d}d ago" }
    }.getOrDefault("—")
}
