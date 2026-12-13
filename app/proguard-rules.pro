# ProGuard / R8 Rules for Koi

# Kotlinx Serialization Rules
-keepattributes *Annotation*, InnerClasses, EnclosingMethod
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}
-keepclassmembers class * {
    *** Companion;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class io.github.omkarspace.koi.data.remote.api.** {
    <fields>;
    <methods>;
}
-keepclassmembers class io.github.omkarspace.koi.data.remote.dto.** {
    <fields>;
    <methods>;
}
-keepclassmembers class io.github.omkarspace.koi.domain.model.** {
    <fields>;
    <methods>;
}
-keepclassmembers class io.github.omkarspace.koi.util.LibraryBackupEntry {
    <fields>;
    <methods>;
}
-keepclassmembers class io.github.omkarspace.koi.util.SettingsBackupPayload {
    <fields>;
    <methods>;
}
-keepclassmembers class io.github.omkarspace.koi.util.StowFullBackup {
    <fields>;
    <methods>;
}
-keepclassmembers class io.github.omkarspace.koi.util.TranscriptCue {
    <fields>;
    <methods>;
}
-keepclassmembers class io.github.omkarspace.koi.data.engine.Stow* {
    <fields>;
    <methods>;
}

# Room SQLite Rules
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**
-keep class io.github.omkarspace.koi.data.local.StowDatabase_Impl {
    <init>(...);
}
-keepclassmembers class io.github.omkarspace.koi.data.local.** {
    <fields>;
    <methods>;
}

# OkHttp & Okio Rules
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# Coroutines Rules
-dontwarn kotlinx.coroutines.**
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}

# youtubedl-android / yt-dlp / FFmpeg / Aria2c / Jackson / Apache Commons
-keep class com.yausername.** { *; }
-dontwarn com.yausername.**
-keep class com.fasterxml.jackson.** { *; }
-dontwarn com.fasterxml.jackson.**
-keep class org.apache.commons.** { *; }
-dontwarn org.apache.commons.**


