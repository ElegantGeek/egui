# EGUI demo has no JNI entry points; keep native method names for any future native code.
-keepclasseswithmembernames class * {
    native <methods>;
}
