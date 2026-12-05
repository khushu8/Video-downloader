# youtubedl-android (yt-dlp wrapper) uses Jackson reflection internally
-keep class com.yausername.** { *; }
-keep class com.fasterxml.jackson.** { *; }
-dontwarn com.fasterxml.jackson.**
-dontwarn java.beans.**
-dontwarn org.w3c.dom.bootstrap.DOMImplementationRegistry
-dontwarn org.apache.commons.**

# App models serialized with kotlinx.serialization
-keepclassmembers @kotlinx.serialization.Serializable class com.khushu8.videodownloader.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
