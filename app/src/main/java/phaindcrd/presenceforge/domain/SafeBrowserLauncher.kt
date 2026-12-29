package phaindcrd.presenceforge.domain

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URI
import java.net.URL

/**
 * Validates and launches external browser links strictly over HTTPS with [Intent.CATEGORY_BROWSABLE].
 * Blocks cleartext `http://`, `file://`, `content://`, `javascript:`, `intent:`, URL credentials,
 * control characters, and malformed URIs before delegating to Android's browser chooser.
 */
object SafeBrowserLauncher {

    fun isSafeExternalHttpsUrl(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.length > 2048) return false
        if (trimmed.contains('\\') || trimmed.any { it.isWhitespace() || it.isISOControl() }) return false
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
        val url = runCatching { URL(trimmed) }.getOrNull() ?: return false
        val host = uri.host?.trim().orEmpty()
        if (!uri.scheme.equals("https", ignoreCase = true) || !url.protocol.equals("https", ignoreCase = true)) {
            return false
        }
        if (host.isEmpty() || !host.equals(url.host, ignoreCase = true)) return false
        if (!uri.rawUserInfo.isNullOrEmpty() || !url.userInfo.isNullOrEmpty()) return false
        if (uri.port != -1 && uri.port != 443) return false
        if (url.port != -1 && url.port != 443) return false
        return true
    }

    fun openHttpsUrl(context: Context, rawUrl: String?): Boolean {
        val clean = rawUrl?.trim().orEmpty()
        if (!isSafeExternalHttpsUrl(clean)) return false
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(clean)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openHttpsUri(context: Context, uri: Uri?): Boolean =
        openHttpsUrl(context, uri?.toString())
}
