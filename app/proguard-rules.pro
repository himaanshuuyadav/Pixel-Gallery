# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.

# Keep attributes needed for stack traces, Kotlin metadata, and serialization/Room reflection
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations
-keep class kotlin.Metadata { *; }

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# Kotlinx Serialization
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.prantiux.pixelgallery.**$$serializer { *; }
-keepclassmembers class com.prantiux.pixelgallery.** {
    *** Companion;
}
-keepclasseswithmembers class com.prantiux.pixelgallery.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room Database
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Parcelize
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# Aire native image processing (JNI)
-keep class com.awxkee.aire.** { *; }
-dontwarn com.awxkee.aire.**

# Keep Adjustment subclass names so Adjustment.name (simpleName) matches VariableFilterTypes in release builds
-keepnames class * implements com.prantiux.pixelgallery.domain.model.editor.Adjustment

# Glide & ZoomImage
-keep public class * implements com.bumptech.glide.module.GlideModule
-keep class * extends com.bumptech.glide.module.AppGlideModule {
    <init>(...);
}
-dontwarn com.bumptech.glide.**

# Coil
-dontwarn coil.**

# Media3 / ExoPlayer / Transformer / Video Effects
-dontwarn androidx.media3.**
-keep class androidx.media3.transformer.** { *; }
-keep class androidx.media3.effect.** { *; }
-keep class com.prantiux.pixelgallery.ui.screens.edit.video.GainAndFadeAudioProcessor { *; }
-keep class com.prantiux.pixelgallery.ui.screens.edit.video.VideoEffectsPipeline { *; }

# ML Kit
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**

# Haze & Security Crypto
-dontwarn dev.chrisbanes.haze.**
-dontwarn com.google.crypto.tink.**
-dontwarn androidx.biometric.**
