package phaindcrd.presenceforge.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.delay
import phaindcrd.presenceforge.BuildConfig
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.domain.AboutBuildInfoFormatter
import phaindcrd.presenceforge.domain.ProjectLinks
import phaindcrd.presenceforge.engine.DiscordSdkAndroidBridge
import phaindcrd.presenceforge.ui.theme.LocalPresenceColors
import phaindcrd.presenceforge.ui.theme.ThemedCard
import phaindcrd.presenceforge.ui.theme.clippedClickable

private const val EASTER_EGG_TAPS = 7

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutSection() {
    val semantic = LocalPresenceColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val primary = MaterialTheme.colorScheme.primary

    var tapCount by rememberSaveable { mutableIntStateOf(0) }
    var showEasterEgg by rememberSaveable { mutableStateOf(false) }
    var copiedFeedback by remember { mutableStateOf(false) }
    var openLinkFailed by remember { mutableStateOf(false) }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(2500L)
            copiedFeedback = false
        }
    }
    LaunchedEffect(openLinkFailed) {
        if (openLinkFailed) {
            delay(3000L)
            openLinkFailed = false
        }
    }

    val appIconBitmap = remember(context) {
        runCatching {
            context.packageManager
                .getApplicationIcon(context.applicationInfo)
                .toBitmap(width = 128, height = 128)
                .asImageBitmap()
        }.getOrNull()
    }

    val sdkBundled = DiscordSdkAndroidBridge.isSdkBundled
    val sdkStatusLabel = stringResource(
        if (sdkBundled) R.string.about_sdk_bundled else R.string.about_sdk_not_bundled
    )
    val buildInfoText = remember(sdkBundled) {
        AboutBuildInfoFormatter.format(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            buildType = BuildConfig.BUILD_TYPE,
            applicationId = BuildConfig.APPLICATION_ID,
            sdkBundled = sdkBundled,
            androidRelease = Build.VERSION.RELEASE.orEmpty().ifBlank { "Unknown" },
            androidSdkInt = Build.VERSION.SDK_INT
        )
    }

    fun openExternalUrl(url: String) {
        val opened = runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.isSuccess
        openLinkFailed = !opened
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 1. Brand Identity Hero Card (preserves 7-tap Forge Easter Egg on header)
        ThemedCard {
            Surface(
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, primary.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    primary.copy(alpha = if (semantic.isDark) 0.16f else 0.10f),
                                    semantic.elevatedSurface
                                )
                            )
                        )
                        .clippedClickable(shape = MaterialTheme.shapes.medium, role = Role.Button) {
                            tapCount++
                            if (tapCount >= EASTER_EGG_TAPS) {
                                showEasterEgg = true
                                tapCount = 0
                            }
                        }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = semantic.cardSurface,
                        border = BorderStroke(1.dp, semantic.border),
                        modifier = Modifier.size(52.dp)
                    ) {
                        if (appIconBitmap != null) {
                            Image(
                                bitmap = appIconBitmap,
                                contentDescription = stringResource(R.string.app_name),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(MaterialTheme.shapes.small)
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = stringResource(R.string.app_name),
                                    tint = primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.about_tagline),
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.mutedText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AboutBadge(
                                text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                accent = true
                            )
                            AboutBadge(
                                text = BuildConfig.BUILD_TYPE,
                                accent = false
                            )
                            AboutBadge(
                                text = ProjectLinks.LICENSE_SPDX,
                                accent = false
                            )
                        }
                    }
                }
            }

            if (tapCount in 4 until EASTER_EGG_TAPS) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.easter_egg_hint, EASTER_EGG_TAPS - tapCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = primary
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.about_desc),
                style = MaterialTheme.typography.bodySmall,
                color = semantic.mutedText
            )

            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.about_highlights_title),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AboutHighlightChip(stringResource(R.string.about_hl_studio))
                AboutHighlightChip(stringResource(R.string.about_hl_presets))
                AboutHighlightChip(stringResource(R.string.about_hl_auto))
                AboutHighlightChip(stringResource(R.string.about_hl_backup))
                AboutHighlightChip(stringResource(R.string.about_hl_locales))
            }
        }

        // 2. Build & Runtime Metadata Card
        ThemedCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.about_build_info_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(buildInfoText))
                        copiedFeedback = true
                    },
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) {
                    Icon(
                        imageVector = if (copiedFeedback) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (copiedFeedback) R.string.about_build_info_copied else R.string.about_copy_build_info
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            AboutRow(stringResource(R.string.about_version_label), "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            AboutRow(stringResource(R.string.about_build_type_label), BuildConfig.BUILD_TYPE)
            AboutRow(stringResource(R.string.about_package_label), BuildConfig.APPLICATION_ID)
            AboutRow(stringResource(R.string.about_sdk_label), sdkStatusLabel)
            AboutRow(stringResource(R.string.about_android_label), "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            AboutRow(stringResource(R.string.about_author_label), ProjectLinks.MAINTAINER)
            AboutRow(stringResource(R.string.about_license_label), ProjectLinks.LICENSE_SPDX)
        }

        // 3. Project Resources & Legal Links Card
        ThemedCard {
            Text(
                text = stringResource(R.string.about_links_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            AboutLinkRow(
                icon = Icons.Rounded.Code,
                title = stringResource(R.string.about_link_repo),
                subtitle = "github.com/Phaindcrd/PresenceForge",
                onClick = { openExternalUrl(ProjectLinks.REPOSITORY) }
            )
            HorizontalDivider(color = semantic.border.copy(alpha = 0.5f))
            AboutLinkRow(
                icon = Icons.Rounded.History,
                title = stringResource(R.string.about_link_changelog),
                subtitle = "CHANGELOG.md",
                onClick = { openExternalUrl(ProjectLinks.CHANGELOG) }
            )
            HorizontalDivider(color = semantic.border.copy(alpha = 0.5f))
            AboutLinkRow(
                icon = Icons.Rounded.PrivacyTip,
                title = stringResource(R.string.about_link_privacy),
                subtitle = "PRIVACY.md",
                onClick = { openExternalUrl(ProjectLinks.PRIVACY_POLICY) }
            )
            HorizontalDivider(color = semantic.border.copy(alpha = 0.5f))
            AboutLinkRow(
                icon = Icons.Rounded.SupportAgent,
                title = stringResource(R.string.about_link_support),
                subtitle = "SUPPORT.md",
                onClick = { openExternalUrl(ProjectLinks.SUPPORT) }
            )
            HorizontalDivider(color = semantic.border.copy(alpha = 0.5f))
            AboutLinkRow(
                icon = Icons.Rounded.Group,
                title = stringResource(R.string.about_link_contributing),
                subtitle = "CONTRIBUTING.md",
                onClick = { openExternalUrl(ProjectLinks.CONTRIBUTING) }
            )
            HorizontalDivider(color = semantic.border.copy(alpha = 0.5f))
            AboutLinkRow(
                icon = Icons.Rounded.Gavel,
                title = stringResource(R.string.about_link_licenses),
                subtitle = "LICENSE · THIRD_PARTY_LICENSES.md",
                onClick = { openExternalUrl(ProjectLinks.THIRD_PARTY_LICENSES) }
            )

            if (openLinkFailed) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.about_open_link_failed),
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.warning
                )
            }

            Spacer(Modifier.height(10.dp))
            Surface(
                color = semantic.elevatedSurface,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.about_footer_disclaimer),
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.mutedText,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }

    if (showEasterEgg) {
        EasterEggDialog(onDismiss = { showEasterEgg = false })
    }
}

@Composable
private fun AboutBadge(text: String, accent: Boolean) {
    val semantic = LocalPresenceColors.current
    val primary = MaterialTheme.colorScheme.primary
    Surface(
        color = if (accent) primary.copy(alpha = 0.18f) else semantic.cardSurface,
        shape = MaterialTheme.shapes.extraSmall,
        border = BorderStroke(1.dp, if (accent) primary.copy(alpha = 0.45f) else semantic.border)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (accent) primary else semantic.mutedText,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun AboutHighlightChip(label: String) {
    val semantic = LocalPresenceColors.current
    Surface(
        color = semantic.elevatedSurface,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, semantic.border)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    val semantic = LocalPresenceColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = semantic.mutedText,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun AboutLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val semantic = LocalPresenceColors.current
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clippedClickable(shape = MaterialTheme.shapes.small, role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = primary,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = semantic.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = stringResource(R.string.about_open_link_cd, title),
            tint = semantic.mutedText,
            modifier = Modifier.size(16.dp)
        )
    }
}
