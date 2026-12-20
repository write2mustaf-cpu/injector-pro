# Keep what the manifest names, let everything else be renamed and stripped: the shape of a
# real minified release build.
-keep class com.haqinpro.fixture.MainActivity { *; }
-keep class com.haqinpro.fixture.SecondActivity { *; }
-keep class com.haqinpro.fixture.MenuActivity { *; }
-keep class com.haqinpro.fixture.ObfActivity { *; }
# Renamed on purpose: the injector must resolve the real superclass chain.
-keep,allowobfuscation class com.haqinpro.fixture.BaseActivity { *; }
-keepclassmembers class * extends android.app.Activity {
    protected void onCreate(android.os.Bundle);
    public void onResume();
    public void onPause();
}
-dontwarn android.**
-dontwarn java.**
-allowaccessmodification
-repackageclasses
