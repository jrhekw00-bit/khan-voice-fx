# Keep JNI methods on KhanAudioEngine
-keepclasseswithmembernames class com.khanvoicefx.audio.NativeAudioBridge {
    native <methods>;
}
-keep class com.khanvoicefx.audio.NativeEngineTelemetry { *; }
