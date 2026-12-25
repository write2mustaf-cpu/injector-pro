import java.security.MessageDigest

plugins {
    // AGP is on the classpath through buildSrc (the literal-encryption transform needs it),
    // so it is applied by id and its version comes from libs.versions.toml only in the catalog.
    id("com.android.application") apply false
    id("com.android.library") apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
}

val haqinVersionCode = 35
val haqinVersionName = "3.4.0"
extra["haqinVersionCode"] = haqinVersionCode
extra["haqinVersionName"] = haqinVersionName

// Key for the build-time literal encryption. It is not a secret: it has to ship with the APK to
// decode anything. It only raises the cost of reading the dex by hand.
extra["haqinStringKeyHex"] = MessageDigest.getInstance("SHA-256")
    .digest("haqin.strings|$haqinVersionCode".toByteArray())
    .joinToString("") { "%02x".format(it) }
    .take(32)

tasks.register<Delete>("clean") {
    delete(rootProject.layout.buildDirectory)
}

tasks.register<Exec>("qualityCheck") {
    group = "verification"
    description = "Fails on forbidden markers: TODO/FIXME, console output, WebView, swallowed exceptions."
    commandLine("bash", "tools/check_policy.sh")
}
