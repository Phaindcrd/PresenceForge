package phaindcrd.presenceforge.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import phaindcrd.presenceforge.ui.theme.LocalReducedMotion
import phaindcrd.presenceforge.ui.theme.MotionAwareAnimatedVisibility
import phaindcrd.presenceforge.ui.theme.PresenceOutlinedButton
import phaindcrd.presenceforge.ui.theme.PresenceStatusBadge
import phaindcrd.presenceforge.ui.theme.ThemedCard
import phaindcrd.presenceforge.ui.theme.clippedClickable

internal const val EASTER_EGG_TAPS = 7
internal const val EASTER_EGG_HINT_START = 4

/**
 * Pure tap-progress state for the About brand-card Easter egg.
 * Tracks [displayedRemaining] separately from [tapCount] so unlocking on tap 7 resets
 * [tapCount] to 0 while keeping [displayedRemaining] at 0 (never flashing "7 more taps"
 * while the hint text animates out).
 */
internal data class AboutEasterEggState(
    val tapCount: Int = 0,
    val hintVisible: Boolean = false,
    val displayedRemaining: Int = 0
) {
    fun registerTap(): Pair<AboutEasterEggState, Boolean> {
        val next = tapCount + 1
        return if (next >= EASTER_EGG_TAPS) {
            AboutEasterEggState(tapCount = 0, hintVisible = false, displayedRemaining = 0) to true
        } else {
            val remaining = (EASTER_EGG_TAPS - next).coerceAtLeast(0)
            val showHint = next >= EASTER_EGG_HINT_START
            AboutEasterEggState(
                tapCount = next,
                hintVisible = showHint,
                displayedRemaining = if (showHint) remaining else displayedRemaining
            ) to false
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutSection() {
    val semantic = LocalPresenceColors.current
    val reducedMotion = LocalReducedMotion.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val primary = MaterialTheme.colorScheme.primary

    var eggState by remember { mutableStateOf(AboutEasterEggState()) }
    var showEasterEgg by rememberSaveable { mutableStateOf(false) }
    var copiedFeedback by remember { mutableStateOf(false) }
    var openLinkFailedSection by remember { mutableIntStateOf(0) }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(2500L)
            copiedFeedback = false
        }
    }
    LaunchedEffect(openLinkFailedSection) {
        if (openLinkFailedSection != 0) {
            delay(3500L)
            openLinkFailedSection = 0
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
    val unknownLabel = stringResource(R.string.about_unknown_value)
    val androidReleaseDisplay = Build.VERSION.RELEASE.orEmpty().ifBlank { unknownLabel }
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

    val openExternalUrl: (String, Int) -> Unit = remember(context) {
        { url, sectionId ->
            val opened = phaindcrd.presenceforge.domain.SafeBrowserLauncher.openHttpsUrl(context, url)
            openLinkFailedSection = if (opened) 0 else sectionId
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Brand Identity & Key Capabilities (single-layer card, preserves 7-tap Forge Easter Egg)
        ThemedCard {
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(primary.copy(alpha = 0.85f))
            )
            Spacer(Modifier.height(12.dp))

            Surface(
                color = semantic.elevatedSurface.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, semantic.border.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .clippedClickable(shape = MaterialTheme.shapes.medium, role = Role.Button) {
                            val (nextState, unlocked) = eggState.registerTap()
                            eggState = nextState
                            if (unlocked) {
                                showEasterEgg = true
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = semantic.elevatedSurface,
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

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() }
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
                        PresenceStatusBadge(
                            label = "v${BuildConfig.VERSION_NAME}",
                            color = primary
                        )
                        PresenceStatusBadge(
                            label = BuildConfig.BUILD_TYPE,
                            color = semantic.mutedText
                        )
                        PresenceStatusBadge(
                            label = ProjectLinks.LICENSE_SPDX,
                            color = semantic.mutedText
                        )
                    }
                }
            }
            }

            MotionAwareAnimatedVisibility(visible = eggState.hintVisible) {
                Text(
                    text = stringResource(R.string.easter_egg_hint, eggState.displayedRemaining),
                    style = MaterialTheme.typography.labelSmall,
                    color = primary,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.about_desc),
                style = MaterialTheme.typography.bodySmall,
                color = semantic.mutedText
            )

            HorizontalDivider(
                color = semantic.border.copy(alpha = 0.55f),
                modifier = Modifier.padding(vertical = 12.dp)
            )

            Text(
                text = stringResource(R.string.about_highlights_title),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AboutHighlightChip(stringResource(R.string.about_hl_studio))
                AboutHighlightChip(stringResource(R.string.about_hl_presets))
                AboutHighlightChip(stringResource(R.string.about_hl_auto))
                AboutHighlightChip(stringResource(R.string.about_hl_diagnostics))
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
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                        .semantics { heading() }
                )
                AnimatedContent(
                    targetState = copiedFeedback,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            fadeIn(tween(140)) togetherWith fadeOut(tween(110))
                        }
                    },
                    label = "copyBuildInfoState"
                ) { isCopied ->
                    PresenceOutlinedButton(
                        text = stringResource(
                            if (isCopied) R.string.about_build_info_copied else R.string.about_copy_build_info
                        ),
                        onClick = {
                            clipboard.setText(AnnotatedString(buildInfoText))
                            copiedFeedback = true
                        },
                        leadingIcon = if (isCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        compact = false,
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            MotionAwareAnimatedVisibility(visible = copiedFeedback) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = semantic.success,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.about_build_info_copied_msg),
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.success
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            AboutRow(
                label = stringResource(R.string.about_version_label),
                value = "v${BuildConfig.VERSION_NAME}"
            )
            AboutRow(
                label = stringResource(R.string.about_build_type_label),
                value = BuildConfig.BUILD_TYPE
            )
            AboutRow(
                label = stringResource(R.string.about_package_label),
                value = BuildConfig.APPLICATION_ID
            )
            AboutStatusRow(
                label = stringResource(R.string.about_sdk_label),
                badgeText = sdkStatusLabel,
                badgeColor = if (sdkBundled) semantic.success else semantic.warning
            )
            AboutRow(
                label = stringResource(R.string.about_android_label),
                value = "Android $androidReleaseDisplay (API ${Build.VERSION.SDK_INT})"
            )
            AboutRow(
                label = stringResource(R.string.about_author_label),
                value = ProjectLinks.MAINTAINER
            )
            AboutRow(
                label = stringResource(R.string.about_license_label),
                value = ProjectLinks.LICENSE_SPDX
            )
        }

        // 3. Source Code, Documentation & Support Card
        ThemedCard {
            Text(
                text = stringResource(R.string.about_links_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(6.dp))
            AboutLinkRow(
                icon = Icons.Rounded.Code,
                title = stringResource(R.string.about_link_repo),
                subtitle = "github.com/Phaindcrd/PresenceForge",
                onClick = { openExternalUrl(ProjectLinks.REPOSITORY, 3) }
            )
            HorizontalDivider(color = semantic.border.copy(alpha = 0.45f))
            AboutLinkRow(
                icon = Icons.Rounded.BugReport,
                title = stringResource(R.string.about_link_issues),
                subtitle = "github.com/Phaindcrd/PresenceForge/issues",
                onClick = { openExternalUrl(ProjectLinks.ISSUES, 3) }
            )
            HorizontalDivider(color = semantic.border.copy(alpha = 0.45f))
            AboutLinkRow(
                icon = Icons.Rounded.History,
                title = stringResource(R.string.about_link_changelog),
                subtitle = "CHANGELOG.md",
                onClick = { openExternalUrl(ProjectLinks.CHANGELOG, 3) }
            )
            HorizontalDivider(color = semantic.border.copy(alpha = 0.45f))
            AboutLinkRow(
                icon = Icons.Rounded.PrivacyTip,
                title = stringResource(R.string.about_link_privacy),
                subtitle = "PRIVACY.md",
                onClick = { openExternalUrl(ProjectLinks.PRIVACY_POLICY, 3) }
            )
            HorizontalDivider(color = semantic.border.copy(alpha = 0.45f))
            AboutLinkRow(
                icon = Icons.Rounded.Security,
                title = stringResource(R.string.about_link_security),
                subtitle = "SECURITY.md",
                onClick = { openExternalUrl(ProjectLinks.SECURITY_POLICY, 3) }
            )
            HorizontalDivider(color = semantic.border.copy(alpha = 0.45f))
            AboutLinkRow(
                icon = Icons.Rounded.SupportAgent,
                title = stringResource(R.string.about_link_support),
                subtitle = "SUPPORT.md",
                onClick = { openExternalUrl(ProjectLinks.SUPPORT, 3) }
            )
            HorizontalDivider(color = semantic.border.copy(alpha = 0.45f))
            AboutLinkRow(
                icon = Icons.Rounded.Group,
                title = stringResource(R.string.about_link_contributing),
                subtitle = "CONTRIBUTING.md",
                onClick = { openExternalUrl(ProjectLinks.CONTRIBUTING, 3) }
            )

            MotionAwareAnimatedVisibility(visible = openLinkFailedSection == 3) {
                AboutLinkErrorBanner()
            }
        }

        // 4. Licensing & Third-Party Notices Card
        ThemedCard {
            Text(
                text = stringResource(R.string.about_legal_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(6.dp))
            AboutLinkRow(
                icon = Icons.Rounded.VerifiedUser,
                title = stringResource(R.string.about_link_license_mit),
                subtitle = "LICENSE",
                onClick = { openExternalUrl(ProjectLinks.LICENSE_FILE, 4) }
            )
            HorizontalDivider(color = semantic.border.copy(alpha = 0.45f))
            AboutLinkRow(
                icon = Icons.Rounded.Gavel,
                title = stringResource(R.string.about_link_licenses),
                subtitle = "THIRD_PARTY_LICENSES.md",
                onClick = { openExternalUrl(ProjectLinks.THIRD_PARTY_LICENSES, 4) }
            )

            MotionAwareAnimatedVisibility(visible = openLinkFailedSection == 4) {
                AboutLinkErrorBanner()
            }

            Spacer(Modifier.height(10.dp))
            Surface(
                color = semantic.elevatedSurface,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, semantic.border.copy(alpha = 0.65f)),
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
private fun AboutLinkErrorBanner() {
    val semantic = LocalPresenceColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(top = 8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = semantic.warning,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = stringResource(R.string.about_open_link_failed),
            style = MaterialTheme.typography.labelSmall,
            color = semantic.warning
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
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    val semantic = LocalPresenceColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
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
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun AboutStatusRow(
    label: String,
    badgeText: String,
    badgeColor: androidx.compose.ui.graphics.Color
) {
    val semantic = LocalPresenceColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = semantic.mutedText,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        PresenceStatusBadge(
            label = badgeText,
            color = badgeColor,
            showDot = true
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
            .heightIn(min = 54.dp)
            .clippedClickable(shape = MaterialTheme.shapes.medium, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = primary.copy(alpha = 0.12f),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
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
