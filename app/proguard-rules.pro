-keep class com.haqinpro.** { *; }
# SilentInstaller reaches Shizuku's private shell factory by name.
-keep class rikka.shizuku.** { *; }
-dontwarn rikka.shizuku.**
-dontwarn org.jf.dexlib2.**
-dontwarn com.google.common.**
-keep class com.google.common.** { *; }
