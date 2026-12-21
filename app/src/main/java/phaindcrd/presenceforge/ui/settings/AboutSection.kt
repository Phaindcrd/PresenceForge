package phaindcrd.presenceforge.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import phaindcrd.presenceforge.BuildConfig
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.ui.theme.LocalPresenceColors
import phaindcrd.presenceforge.ui.theme.ThemedCard
import phaindcrd.presenceforge.ui.theme.clippedClickable

private const val REPO_URL = "https://github.com/Phaindcrd/PresenceForge"
private const val EASTER_EGG_TAPS = 7

@Composable
fun AboutSection() {
    val semantic = LocalPresenceColors.current
    val context = LocalContext.current
    var tapCount by rememberSaveable { mutableIntStateOf(0) }
    var showEasterEgg by rememberSaveable { mutableStateOf(false) }

    ThemedCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clippedClickable(shape = MaterialTheme.shapes.small, role = Role.Button) {
                    tapCount++
                    if (tapCount >= EASTER_EGG_TAPS) {
                        showEasterEgg = true
                        tapCount = 0
                    }
                }
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.about_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        if (tapCount in 4 until EASTER_EGG_TAPS) {
            Text(
                text = stringResource(R.string.easter_egg_hint, EASTER_EGG_TAPS - tapCount),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.about_desc), style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
        Spacer(Modifier.height(8.dp))
        AboutRow(stringResource(R.string.about_app_label), "PresenceForge")
        AboutRow(stringResource(R.string.about_version_label), "v${BuildConfig.VERSION_NAME}")
        AboutRow(stringResource(R.string.about_package_label), BuildConfig.APPLICATION_ID)
        AboutRow(stringResource(R.string.about_author_label), "Phaindcrd")

        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clippedClickable(shape = MaterialTheme.shapes.small, role = Role.Button) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL))) }
                }
                .padding(horizontal = 4.dp)
        ) {
            Text(REPO_URL, color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.OpenInNew, contentDescription = stringResource(R.string.about_open_repo_cd), tint = MaterialTheme.colorScheme.primary)
        }
    }

    if (showEasterEgg) {
        EasterEggDialog(onDismiss = { showEasterEgg = false })
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    val semantic = LocalPresenceColors.current
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}
