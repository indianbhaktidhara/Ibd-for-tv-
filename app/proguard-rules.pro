# Keep WebView @JavascriptInterface methods for YouTube HD Player bridge
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes *Annotation*

# Keep Retrofit & Moshi models and adapters
-keepclasseswithmembers class * {
    @retrofit2.http.* <methods>;
}
-keep class com.example.data.remote.** { *; }
-keep class com.example.data.model.** { *; }

# Keep Room entities and database classes
-keep class com.example.data.local.** { *; }

# Keep Compose / Coroutines
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
