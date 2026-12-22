package phaindcrd.presenceforge.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.Button
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import phaindcrd.presenceforge.MainActivity
import phaindcrd.presenceforge.service.KeeperPublishStatus
import phaindcrd.presenceforge.service.PresenceKeeperService

class PresenceGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PresenceGlanceWidget()
}

class PresenceGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = PresenceKeeperService.snapshot.value
        val openIntent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        provideContent {
            WidgetBody(
                title = snap.activeTitle,
                details = snap.activeDetails,
                isLive = snap.status == KeeperPublishStatus.LIVE,
                openIntent = openIntent
            )
        }
    }
}

@Composable
private fun WidgetBody(title: String, details: String, isLive: Boolean, openIntent: Intent) {
    Column(
        modifier = GlanceModifier.fillMaxSize().background(Color(0xFF14161B)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (isLive) "● LIVE · $title" else "PresenceForge · $title",
            style = TextStyle(color = ColorProvider(Color.White), fontWeight = FontWeight.Bold)
        )
        if (details.isNotBlank()) {
            Text(text = details, style = TextStyle(color = ColorProvider(Color(0xFF9EA4B0))))
        }
        Spacer(GlanceModifier.height(8.dp))
        Row(horizontalAlignment = Alignment.Start) {
            Button(if (isLive) "Pause" else "Resume", onClick = actionRunCallback<TogglePauseAction>())
            Spacer(GlanceModifier.width(4.dp))
            Button("Next", onClick = actionRunCallback<NextPresetAction>())
            Spacer(GlanceModifier.width(4.dp))
            Button("Clear", onClick = actionRunCallback<ClearPresenceAction>())
            Spacer(GlanceModifier.width(4.dp))
            Button("Studio", onClick = actionStartActivity(openIntent))
        }
    }
}

class TogglePauseAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val snap = PresenceKeeperService.snapshot.value
        PresenceKeeperService.sendAction(
            context,
            if (snap.status == KeeperPublishStatus.LIVE) PresenceKeeperService.ACTION_PAUSE else PresenceKeeperService.ACTION_RESUME
        )
    }
}
class NextPresetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        PresenceKeeperService.sendAction(context, PresenceKeeperService.ACTION_NEXT_PRESET)
    }
}
class ClearPresenceAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        PresenceKeeperService.sendAction(context, PresenceKeeperService.ACTION_CLEAR)
        runCatching { PresenceGlanceWidget().update(context, glanceId) }
    }
}
