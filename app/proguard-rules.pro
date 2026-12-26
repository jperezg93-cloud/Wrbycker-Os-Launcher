# wrbycker OS — Production R8 / ProGuard Rules (Zero Firebase, Zero WebView)

# Preserve stacktrace readability & generic/annotation metadata for Moshi + Kotlin
-keepattributes SourceFile, LineNumberTable, Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations, AnnotationDefault
-keep class kotlin.Metadata { *; }

# Keep Moshi @JsonClass domain models, enums, fields, constructors, and KSP-generated adapters
-keep @com.squareup.moshi.JsonClass class * { *; }
-keep class com.wrbycker.os.domain.model.** { *; }
-keepclassmembers class com.wrbycker.os.domain.model.** {
    public <init>(...);
    <fields>;
}
-keepclassmembers enum com.wrbycker.os.domain.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class com.wrbycker.os.domain.model.**JsonAdapter { *; }
-keep class com.squareup.moshi.** { *; }
-dontwarn com.squareup.moshi.**

# Keep JSON Backup & Cache codecs
-keep class com.wrbycker.os.data.JsonBackupCodec { *; }

# Keep Android launcher Activity, zero-permission media bridge, and adaptive wallpaper analyzer
-keep public class com.example.MainActivity { *; }
-keep interface com.wrbycker.os.engine.MediaNotificationsBridge { *; }
-keep class com.wrbycker.os.engine.DefaultMediaNotificationsBridge { *; }
-keep class com.wrbycker.os.engine.ActiveMediaSnapshot { *; }
-keep class com.wrbycker.os.core.theme.AdaptiveWallpaperInk { *; }
-keep class com.wrbycker.os.core.theme.WallpaperLuminanceAnalyzer { *; }
-keep enum com.wrbycker.os.domain.model.WidgetShapeType { *; }

# OkHttp 4.12 / Okio / TLS platform providers
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn java.lang.invoke.**

# Kotlin Coroutines & DataStore Preferences
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}
-dontwarn kotlinx.coroutines.**
