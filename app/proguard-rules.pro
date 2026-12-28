# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.novafiles.ai.**$$serializer { *; }
-keepclassmembers class com.novafiles.ai.** { *** Companion; }
-keepclasseswithmembers class com.novafiles.ai.** { kotlinx.serialization.KSerializer serializer(...); }

# ML Kit OCR
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**

# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Coil
-dontwarn coil.**
-dontwarn okhttp3.**
-dontwarn okio.**
