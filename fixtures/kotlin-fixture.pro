# Keep the activity the manifest names; shrink and rename everything else (including stdlib).
-keep class com.haqinpro.fixturekt.KtActivity { public *; }
-keepclassmembers class com.haqinpro.fixturekt.KtActivity {
    protected void onCreate(android.os.Bundle);
}
# A data class is a Kotlin-only shape: `copy$default` exists in no Java class.
-keep class com.haqinpro.fixturekt.KtActivity$Report { *; }
-dontwarn android.**
-dontwarn kotlin.**
-dontwarn java.**
-allowaccessmodification
-repackageclasses
-keepattributes *Annotation*
