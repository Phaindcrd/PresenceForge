package phaindcrd.presenceforge.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import phaindcrd.presenceforge.data.prefs.AppPreferences

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = AppPreferences(context.applicationContext).prefs.first()
                if (prefs.restoreOnBoot && prefs.showRichPresence && prefs.lastActivityJson.isNotBlank()) {
                    PresenceKeeperService.startPublish(context.applicationContext, prefs.lastActivityJson)
                }
            } finally { pending.finish() }
        }
    }
}
