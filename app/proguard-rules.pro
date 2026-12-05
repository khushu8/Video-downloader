# youtubedl-android (yt-dlp wrapper) uses Jackson reflection internally
-keep class com.yausername.** { *; }
-keep class com.fasterxml.jackson.** { *; }
-dontwarn com.fasterxml.jackson.**
-dontwarn java.beans.**
-dontwarn org.w3c.dom.bootstrap.DOMImplementationRegistry
-dontwarn org.apache.commons.**
# The engine unzips its bundled Python with commons-compress, which creates its zip
# "extra field" classes by reflection in a static initializer. Without these rules R8
# removes their constructors and the engine fails with ExceptionInInitializerError.
-keep class org.apache.commons.compress.** { *; }
-keep class org.apache.commons.io.** { *; }

# App models serialized with kotlinx.serialization
-keepclassmembers @kotlinx.serialization.Serializable class com.khushu8.videodownloader.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
