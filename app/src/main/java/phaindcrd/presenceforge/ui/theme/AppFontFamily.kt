package phaindcrd.presenceforge.ui.theme

import androidx.annotation.StringRes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import phaindcrd.presenceforge.R

@Immutable
enum class AppFontFamily(
    @StringRes val nameRes: Int,
    @StringRes val sampleRes: Int
) {
    NUNITO(R.string.font_nunito_name, R.string.font_nunito_sample),
    INTER(R.string.font_inter_name, R.string.font_inter_sample),
    INTER_DISPLAY(R.string.font_inter_display_name, R.string.font_inter_display_sample),
    SYSTEM_DEFAULT(R.string.font_system_name, R.string.font_system_sample),
    CARLITO(R.string.font_carlito_name, R.string.font_carlito_sample),
    LIBERATION_SANS(R.string.font_liberation_sans_name, R.string.font_liberation_sans_sample),
    DEJAVU_CONDENSED(R.string.font_dejavu_condensed_name, R.string.font_dejavu_condensed_sample),
    LIBERATION_SERIF(R.string.font_liberation_serif_name, R.string.font_liberation_serif_sample),
    DEJAVU_SERIF(R.string.font_dejavu_serif_name, R.string.font_dejavu_serif_sample),
    LIBERATION_MONO(R.string.font_liberation_mono_name, R.string.font_liberation_mono_sample);

    fun toComposeFontFamily(): FontFamily = when (this) {
        SYSTEM_DEFAULT -> FontFamily.Default
        NUNITO -> FontFamily(
            Font(R.font.nunito_regular, FontWeight.Light),
            Font(R.font.nunito_regular, FontWeight.Normal),
            Font(R.font.nunito_medium, FontWeight.Medium),
            Font(R.font.nunito_semibold, FontWeight.SemiBold),
            Font(R.font.nunito_bold, FontWeight.Bold)
        )
        INTER -> FontFamily(
            Font(R.font.inter_light, FontWeight.Light),
            Font(R.font.inter_regular, FontWeight.Normal),
            Font(R.font.inter_medium, FontWeight.Medium),
            Font(R.font.inter_semibold, FontWeight.SemiBold),
            Font(R.font.inter_bold, FontWeight.Bold)
        )
        INTER_DISPLAY -> FontFamily(
            Font(R.font.inter_display_regular, FontWeight.Normal),
            Font(R.font.inter_display_regular, FontWeight.Medium),
            Font(R.font.inter_display_bold, FontWeight.SemiBold),
            Font(R.font.inter_display_bold, FontWeight.Bold)
        )
        CARLITO -> FontFamily(
            Font(R.font.carlito_regular, FontWeight.Normal),
            Font(R.font.carlito_regular, FontWeight.Medium),
            Font(R.font.carlito_bold, FontWeight.SemiBold),
            Font(R.font.carlito_bold, FontWeight.Bold)
        )
        LIBERATION_SANS -> FontFamily(
            Font(R.font.liberation_sans_regular, FontWeight.Normal),
            Font(R.font.liberation_sans_regular, FontWeight.Medium),
            Font(R.font.liberation_sans_bold, FontWeight.SemiBold),
            Font(R.font.liberation_sans_bold, FontWeight.Bold)
        )
        DEJAVU_CONDENSED -> FontFamily(
            Font(R.font.dejavu_condensed_regular, FontWeight.Normal),
            Font(R.font.dejavu_condensed_regular, FontWeight.Medium),
            Font(R.font.dejavu_condensed_bold, FontWeight.SemiBold),
            Font(R.font.dejavu_condensed_bold, FontWeight.Bold)
        )
        LIBERATION_SERIF -> FontFamily(
            Font(R.font.liberation_serif_regular, FontWeight.Normal),
            Font(R.font.liberation_serif_regular, FontWeight.Medium),
            Font(R.font.liberation_serif_bold, FontWeight.SemiBold),
            Font(R.font.liberation_serif_bold, FontWeight.Bold)
        )
        DEJAVU_SERIF -> FontFamily(
            Font(R.font.dejavu_serif_regular, FontWeight.Normal),
            Font(R.font.dejavu_serif_regular, FontWeight.Medium),
            Font(R.font.dejavu_serif_bold, FontWeight.SemiBold),
            Font(R.font.dejavu_serif_bold, FontWeight.Bold)
        )
        LIBERATION_MONO -> FontFamily(
            Font(R.font.liberation_mono_regular, FontWeight.Normal),
            Font(R.font.liberation_mono_regular, FontWeight.Medium),
            Font(R.font.liberation_mono_bold, FontWeight.SemiBold),
            Font(R.font.liberation_mono_bold, FontWeight.Bold)
        )
    }

    companion object {
        fun fromKey(key: String): AppFontFamily = entries.firstOrNull { it.name == key } ?: NUNITO
    }
}

fun buildPresenceTypography(fontFamily: FontFamily): Typography = Typography(
    headlineSmall = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 17.sp),
    labelSmall = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp)
)
