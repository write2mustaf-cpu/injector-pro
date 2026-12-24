# ---------------------------------------------------------------------------
# Haqin Pro release hardening.
#
# The app is obfuscated and repackaged: only what is reached by name at runtime
# may keep its own name. Everything else — UI, engine, security layers — is
# renamed, shrunk and inlined so the readable structure of the source is gone
# from the APK.
# ---------------------------------------------------------------------------

# Attributes the platform, kotlinx.serialization and Room read at runtime.
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*,AnnotationDefault

# ---- Reached by name ------------------------------------------------------

# Shizuku is called through reflection on its hidden shell API.
-keep class rikka.shizuku.** { *; }
-dontwarn rikka.shizuku.**

# kotlinx.serialization looks the generated serializer up through the companion.
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class ** {
    public static ** Companion;
}
-keepclassmembers class <1> {
    public static <1>$$serializer INSTANCE;
}

# WorkManager and Hilt instantiate workers and components by class name; both ship
# consumer rules, these keep the generated names stable across releases.
-keepnames class * extends androidx.work.ListenableWorker

# ---- Obfuscation strength -------------------------------------------------

# One flat package: the original module/package layout no longer hints at design.
-repackageclasses 'h'
-allowaccessmodification
-overloadaggressively
# Rewrites string constants that carry class names so reflection keeps working
# after renaming.
-adaptclassstrings

# ---- Noise removal --------------------------------------------------------

# Verbose/debug logging disappears from release builds entirely.
-assumenosideeffects class android.util.Log {
    public static *** v(...);
    public static *** d(...);
    public static *** i(...);
}

# ---- Optional library integrations that are not on the classpath ----------
-dontwarn org.jf.dexlib2.**
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.slf4j.**
-dontwarn com.google.common.**
-dontwarn javax.annotation.**
