package phaindcrd.presenceforge.ui.theme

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
    val displayNameEn: String,
    val displayNameVi: String,
    val previewSampleEn: String,
    val previewSampleVi: String
) {
    INTER("Inter (Sans)", "Inter (Hiện đại)", "Clean modern UI typography", "Chữ giao diện hiện đại, rõ dấu"),
    INTER_DISPLAY("Inter Display (Futuristic)", "Inter Display (Tiêu đề)", "Sharp geometric display style", "Nét tiêu đề sắc nét, hiện đại"),
    SYSTEM_DEFAULT("System (Roboto)", "Hệ thống (Roboto)", "Native Android system typeface", "Phông chữ mặc định của Android"),
    CARLITO("Carlito (Friendly Sans)", "Carlito (Mềm mại)", "Friendly humanist sans-serif", "Nét chữ thân thiện, dễ đọc lâu"),
    LIBERATION_SANS("Liberation Sans", "Liberation Sans (Gọn)", "Crisp balanced grotesk", "Nét chữ cân đối, sắc nét"),
    DEJAVU_CONDENSED("DejaVu Condensed (Compact)", "DejaVu Condensed (Gọn hẹp)", "Compact high-density sans", "Kiểu chữ thu gọn, hiển thị nhiều"),
    LIBERATION_SERIF("Liberation Serif", "Liberation Serif (Cổ điển)", "Editorial serif contrast", "Phong cách trang nhã, có chân"),
    DEJAVU_SERIF("DejaVu Serif (Warm)", "DejaVu Serif (Ấm áp)", "Readable classic serif", "Chữ có chân cổ điển, dễ đọc"),
    LIBERATION_MONO("Liberation Mono (Dev)", "Liberation Mono (Lập trình)", "Fixed-width developer style", "Phông đơn cách cho lập trình");

    fun localizedName(isVi: Boolean): String = if (isVi) displayNameVi else displayNameEn
    fun previewSample(isVi: Boolean): String = if (isVi) previewSampleVi else previewSampleEn

    fun toComposeFontFamily(): FontFamily = when (this) {
        SYSTEM_DEFAULT -> FontFamily.Default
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
        fun fromKey(key: String): AppFontFamily = entries.firstOrNull { it.name == key } ?: INTER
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
