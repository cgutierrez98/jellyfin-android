# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.carlos.jellyfinclient.data.api.**$$serializer { *; }
-keep,includedescriptorclasses class com.carlos.jellyfinclient.data.local.**$$serializer { *; }
-keepclassmembers class com.carlos.jellyfinclient.data.api.** { *** Companion; }
-keepclassmembers class com.carlos.jellyfinclient.data.local.** { *** Companion; }

# Retrofit
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn kotlin.reflect.**

# libmpv JNI callbacks
-keep class dev.jdtech.mpv.** { *; }

# Google Cast OptionsProvider (loaded reflectively from AndroidManifest.xml)
-keep class com.carlos.jellyfinclient.cast.CastOptionsProvider {
    public <init>();
    *;
}
-keep class * implements com.google.android.gms.cast.framework.OptionsProvider {
    public <init>();
    *;
}
