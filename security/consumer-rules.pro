# The security module is only reached through the application's own code, so R8 may
# rename all of it. These keep the contract used by reflection-free DI intact and
# silence the optional integrations dexlib2/apksig pull in.
-keep class com.haqinpro.security.SecuritySuite { *; }
-keep class com.haqinpro.security.SecurityEngine { *; }
-keep class com.haqinpro.security.model.** { *; }
-dontwarn org.jf.dexlib2.**
