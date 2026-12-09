# Keep Kotlin Serialization models, serializers, and companion objects
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.bookmedia.gallery.model.**$$serializer { *; }
-keep,includedescriptorclasses class com.bookmedia.gallery.data.**$$serializer { *; }
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}

# OkHttp & Ktor gentle rules
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.slf4j.**
-dontwarn io.ktor.**

# Media3 ExoPlayer keep rules
-keep class androidx.media3.** { *; }
