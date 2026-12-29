package phaindcrd.presenceforge.domain

import androidx.annotation.DrawableRes

/**
 * Legacy bundled drawable resolver.
 *
 * Synthetic `tpl_*` drawable icons have been removed so the app never flashes generated placeholder
 * graphics in large or small image slots; all template and legacy artwork keys now resolve directly
 * to authentic hosted artwork via [phaindcrd.presenceforge.engine.BuiltInArtworkUrlResolver].
 */
object TemplateArtworkResolver {
    val allKeys: Set<String> = emptySet()

    fun isBundledTemplateKey(key: String?): Boolean = false

    @DrawableRes
    fun resolveDrawableRes(key: String?): Int? = null
}
