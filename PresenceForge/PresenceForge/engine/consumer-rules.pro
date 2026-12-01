-keep class phaindcrd.presenceforge.engine.NativeDiscordBridge {
    native <methods>;
}
-keep class phaindcrd.presenceforge.engine.DiscordSdkAndroidBridge { *; }
-keep class com.discord.socialsdk.** { *; }
-dontwarn com.discord.socialsdk.**
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class phaindcrd.presenceforge.engine.**$$serializer { *; }
-keepclassmembers class phaindcrd.presenceforge.engine.** {
    *** Companion;
}
