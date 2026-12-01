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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import phaindcrd.presenceforge.BuildConfig
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.ui.theme.LocalPresenceColors
import phaindcrd.presenceforge.ui.theme.ThemedCard

private const val REPO_URL = "https://github.com/Phaindcrd/PresenceForge"

@Composable
fun AboutSection() {
    val semantic = LocalPresenceColors.current
    val context = LocalContext.current
    ThemedCard {
        Text(stringResource(R.string.about_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.about_desc), style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
        Spacer(Modifier.height(10.dp))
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
