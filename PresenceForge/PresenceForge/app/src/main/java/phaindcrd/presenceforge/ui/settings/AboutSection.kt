package phaindcrd.presenceforge.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import phaindcrd.presenceforge.BuildConfig
import phaindcrd.presenceforge.ui.theme.DarkGreyCard
import phaindcrd.presenceforge.ui.theme.MutedGrey

private const val REPO_URL = "https://github.com/Phaindcrd/PresenceForge"

@Composable
fun AboutSection() {
    val context = LocalContext.current
    DarkGreyCard {
        Text("About PresenceForge", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "PresenceForge lets you craft, preview, and publish custom Discord Rich Presence directly from Android using the official Discord Social SDK local RPC transport.",
            style = MaterialTheme.typography.bodySmall,
            color = MutedGrey
        )
        Spacer(Modifier.height(10.dp))
        AboutRow("Application", "PresenceForge")
        AboutRow("Version", "v${BuildConfig.VERSION_NAME}")
        AboutRow("Package ID", BuildConfig.APPLICATION_ID)
        AboutRow("Author", "Phaindcrd")
        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL)))
                    }
                }
        ) {
            Text(
                text = REPO_URL,
                color = MaterialTheme.colorScheme.primary,
                textDecoration = TextDecoration.Underline,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Icon(Icons.Default.OpenInNew, contentDescription = "Open GitHub repository", tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MutedGrey)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}
