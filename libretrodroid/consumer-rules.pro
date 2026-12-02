# Called from native code (JNI GetMethodID / FindClass): R8 in a consumer must not strip or rename these.
-keepclassmembers class com.swordfish.libretrodroid.GLRetroView {
    private void sendCoreMessage(...);
    private void sendTextInput(...);
    private void sendAchievementEvent(...);
    private void sendAchievementServerCall(...);
    private void sendRumbleEvent(...);
    private void refreshAspectRatio();
    private void onCoreFrameDrawn();
}
-keep class com.swordfish.libretrodroid.AchievementInfo { <init>(...); <fields>; }
# Read and marked taken by the native VFS hand-over (virtualFilesFromJava).
-keep class com.swordfish.libretrodroid.DetachedVirtualFile { <fields>; <methods>; }
# Built and filled field by field by the native core-options reader; read field by field when a value is set.
-keep class com.swordfish.libretrodroid.Variable { <init>(); <fields>; }
# Read field by field when a shader is applied.
-keep class com.swordfish.libretrodroid.GLRetroShader { <fields>; }
# Constructed and thrown by name when a core fails to load or run.
-keep class com.swordfish.libretrodroid.RetroException { <init>(int); }
