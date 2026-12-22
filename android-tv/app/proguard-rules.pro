# Keep generics & annotations for Gson + Compose
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes Exceptions,InnerClasses,EnclosingMethod

# App data models (Gson serialization)
-keep class com.boxstream.player.data.** { *; }

# LibVLC JNI bridge & callbacks (must not be obfuscated or stripped by R8)
-keep class org.videolan.libvlc.** { *; }
-dontwarn org.videolan.libvlc.**

# AndroidX Media3 / ExoPlayer reflection & layout inflation
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# OkHttp / Okio / Gson
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
