# UP Bhulekh App ProGuard Rules

# Keep Hilt generated classes
-keep class dagger.hilt.** { *; }
-keep class * extends dagger.hilt.android.HiltAndroidApp
-keep class * extends dagger.hilt.android.HiltViewModel

# Keep Room entities and DAOs
-keep class com.upbhulekh.app.data.db.** { *; }
-keepclassmembers class com.upbhulekh.app.data.db.** { *; }

# Keep API models (serialization)
-keep class com.upbhulekh.app.data.api.** { *; }
-keepclassmembers class com.upbhulekh.app.data.api.** { *; }

# Keep Repository classes
-keep class com.upbhulekh.app.data.repository.** { *; }

# Keep ViewModels
-keep class com.upbhulekh.app.ui.**.*ViewModel { *; }

# Keep Kotlinx Serialization
-keep class kotlinx.serialization.** { *; }
-keepclassmembers class kotlinx.serialization.** { *; }

# Keep Retrofit and OkHttp
-keep class retrofit2.** { *; }
-keep class okhttp3.** { *; }
-keepclassmembers class okhttp3.** { *; }

# Keep Coroutines
-keep class kotlinx.coroutines.** { *; }

# Keep Coil
-keep class coil3.** { *; }

# Keep Hilt WorkManager
-keep class androidx.hilt.work.** { *; }

# Keep WebView JavaScript Interface
-keepclassmembers class com.upbhulekh.app.ui.webview.WebAppInterface {
    @android.webkit.JavascriptInterface *;
}

# Keep Room generated implementations
-keep class * extends androidx.room.RoomDatabase
-keepclassmembers class * extends androidx.room.RoomDatabase { *; }

# Keep Parcelable implementations
-keep class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}

# Keep Enum values
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Don't warn about missing classes that are optional
-dontwarn kotlinx.coroutines.**
-dontwarn retrofit2.**
-dontwarn okhttp3.**
-dontwarn coil3.**
-dontwarn dagger.hilt.**
-dontwarn androidx.hilt.**

# Keep all public classes and members for UI components
-keep public class com.upbhulekh.app.ui.** { *; }
-keepclassmembers class com.upbhulekh.app.ui.** { *; }

# Keep Room TypeConverters
-keep class com.upbhulekh.app.data.db.Converters { *; }

# Keep Hilt Entry Points
-keep class dagger.hilt.android.EntryPointAccessors { *; }

# Keep BuildConfig
-keep class com.upbhulekh.app.BuildConfig { *; }

# Keep R class
-keep class com.upbhulekh.app.R { *; }
-keep class com.upbhulekh.app.R$* { *; }

# Don't optimize/obfuscate for debugging
-dontobfuscate
-dontoptimize
-dontpreverify
-dontnote
-dontwarn