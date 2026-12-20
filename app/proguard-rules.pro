# Folio Release Shrinking & Obfuscation Rules (R8 / ProGuard)

# Preserve source/line metadata for readable local crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ---------------------------------------------------------------------------
# Kotlinx Serialization
# ---------------------------------------------------------------------------
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.folio.reader.domain.model.**$$serializer { *; }
-keepclassmembers class com.folio.reader.domain.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.folio.reader.domain.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# ---------------------------------------------------------------------------
# Room Database Entities, DAOs, and Generated Implementations
# ---------------------------------------------------------------------------
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class com.folio.reader.data.db.** { *; }
-keep @androidx.room.Dao interface com.folio.reader.data.db.** { *; }
-keep class com.folio.reader.data.db.**_Impl { *; }
-dontwarn androidx.room.paging.**

# ---------------------------------------------------------------------------
# Hardened WebView JavaScript Bridge (@JavascriptInterface)
# ---------------------------------------------------------------------------
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepclassmembers class com.folio.reader.ui.components.LocalLatexWebViewKt** {
    @android.webkit.JavascriptInterface <methods>;
}

# ---------------------------------------------------------------------------
# Compose & Core Splash Screen Reflection Safety
# ---------------------------------------------------------------------------
-keep class androidx.core.splashscreen.** { *; }
-keepclassmembers class androidx.core.splashscreen.** { *; }
-keepattributes RuntimeVisibleAnnotations,Signature
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keep class androidx.datastore.preferences.** { *; }

# Keep Kotlin metadata needed by reflection-based serializers and navigation
-keep class kotlin.Metadata { *; }

# Strip verbose debug logs in release builds while preserving warnings/errors
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
