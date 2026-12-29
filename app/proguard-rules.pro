-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class phaindcrd.presenceforge.**$$serializer { *; }
-keepclassmembers class phaindcrd.presenceforge.** { *** Companion; }
-keep class phaindcrd.presenceforge.widget.** { *; }
-keep class com.discord.socialsdk.** { *; }
-dontwarn com.discord.socialsdk.**

# Strip verbose/debug log calls from release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
