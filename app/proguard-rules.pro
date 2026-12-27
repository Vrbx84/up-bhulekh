# UP Info Hub — Minimal R8 / ProGuard Rules

# Preserve line numbers and source file names for crash diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve annotations used by Compose and Android framework
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Preserve enum values()/valueOf() (used by AppThemePreset, SearchMode, PortalMode, etc.)
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve Parcelable creators if any framework/library type implements Parcelable
-keepclassmembers class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}

# Preserve WorkManager CoroutineWorker subclasses instantiated by reflection
-keep class com.upbhulekh.app.data.KhatauniMonitorWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Optional JVM/TLS backend warnings referenced by OkHttp 4.12
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
