package phaindcrd.presenceforge.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import phaindcrd.presenceforge.BuildConfig
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.ui.theme.LocalPresenceColors
import phaindcrd.presenceforge.ui.theme.LocalReducedMotion
import phaindcrd.presenceforge.ui.theme.ThemedCard

private const val REPO_URL = "https://github.com/Phaindcrd/PresenceForge"
private const val EASTER_EGG_TAPS = 7

@Composable
fun AboutSection() {
    val semantic = LocalPresenceColors.current
    val reduced = LocalReducedMotion.current
    val context = LocalContext.current
    var tapCount by remember { mutableIntStateOf(0) }
    var easterEggUnlocked by remember { mutableStateOf(false) }

    ThemedCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    tapCount++
                    if (tapCount >= EASTER_EGG_TAPS) {
                        easterEggUnlocked = !easterEggUnlocked
                        tapCount = 0
                    }
                },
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

        AnimatedVisibility(visible = easterEggUnlocked) {
            val glowAlpha = if (reduced) 0.9f else rememberInfiniteTransition(label = "egg")
                .animateFloat(0.65f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "eggA").value
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    Brush.horizontalGradient(listOf(Color(0xFF3AD6E8).copy(alpha = glowAlpha), Color(0xFFF462B8).copy(alpha = glowAlpha)))
                ),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFF3AD6E8), modifier = Modifier.alpha(glowAlpha))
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
                .clickable { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL))) } }
        ) {
            Text(
                text = REPO_URL,
                color = MaterialTheme.colorScheme.primary,
                textDecoration = TextDecoration.Underline,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Icon(Icons.Default.OpenInNew, contentDescription = stringResource(R.string.about_open_repo_cd), tint = MaterialTheme.colorScheme.primary)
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
