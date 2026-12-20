# Keep the JNI entry class and its native method names for libegui_log_jni.so.
-keep class com.elegantgeek.egui.app.log.EgLogNative { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}

# EGLC Kotlin facade / Android share adapter are plain references, but keep names
# so crash reports and JNI stack traces stay readable.
-keep class com.elegantgeek.egui.app.log.EgLog { *; }
-keep class com.elegantgeek.egui.app.log.EgLog$* { *; }
-keep class dev.eg.eglc.share.EgShare { *; }