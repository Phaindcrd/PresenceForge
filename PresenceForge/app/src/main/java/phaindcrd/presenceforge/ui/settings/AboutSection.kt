package phaindcrd.presenceforge.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
    var tapCount by remember { mutableIntStateOf(0) }
    var easterEggUnlocked by remember { mutableStateOf(false) }

    ThemedCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clippedClickable(shape = RoundedCornerShape(12.dp), role = Role.Button) {
                    tapCount++
                    if (tapCount >= EASTER_EGG_TAPS) {
                        easterEggUnlocked = !easterEggUnlocked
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
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.about_desc), style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
        Spacer(Modifier.height(10.dp))
        AboutRow(stringResource(R.string.about_app_label), "PresenceForge")
        AboutRow(stringResource(R.string.about_version_label), "v${BuildConfig.VERSION_NAME}")
        AboutRow(stringResource(R.string.about_package_label), BuildConfig.APPLICATION_ID)
        AboutRow(stringResource(R.string.about_author_label), "Phaindcrd")

        AnimatedVisibility(visible = easterEggUnlocked, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.easter_egg_title), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                        Text(stringResource(R.string.easter_egg_body), style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                    }
                    TextButton(onClick = { easterEggUnlocked = false }) { Text(stringResource(R.string.action_close)) }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clippedClickable(shape = RoundedCornerShape(12.dp), role = Role.Button) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL))) }
                }
                .padding(horizontal = 4.dp)
        ) {
            Text(REPO_URL, color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.OpenInNew, contentDescription = stringResource(R.string.about_open_repo_cd), tint = MaterialTheme.colorScheme.primary)
        }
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
