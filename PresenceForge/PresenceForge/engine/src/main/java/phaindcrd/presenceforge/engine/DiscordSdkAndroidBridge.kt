package phaindcrd.presenceforge.engine

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

object DiscordSdkAndroidBridge {
    const val DISCORD_PACKAGE = "com.discord"
    val isSdkBundled: Boolean get() = BuildConfig.HAS_DISCORD_SDK

    @Volatile
    var isActivityAttached: Boolean = false
        private set

    fun attachActivity(activity: Activity): Boolean {
        if (!isSdkBundled) return false
        val ok = runCatching {
            val clazz = Class.forName("com.discord.socialsdk.DiscordSocialSdkInit")
            val method = clazz.getMethod("setEngineActivity", Activity::class.java)
            method.invoke(null, activity)
            true
        }.getOrDefault(false)
        isActivityAttached = ok
        return ok
    }

    fun isDiscordInstalled(context: Context): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(DISCORD_PACKAGE, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(DISCORD_PACKAGE, 0)
        }
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    fun getDiscordVersionName(context: Context): String? = try {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(DISCORD_PACKAGE, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(DISCORD_PACKAGE, 0)
        }
        info.versionName
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }
}
