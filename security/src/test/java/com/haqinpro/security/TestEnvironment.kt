package com.haqinpro.security

import com.haqinpro.security.model.SecurityEnvironment

/** A clean, store-installed environment that individual tests bend into a hostile one. */
fun cleanEnvironment(
    signingSha256: List<String> = listOf(CERT),
    expectedSigningSha256: List<String> = listOf(CERT),
): SecurityEnvironment = SecurityEnvironment(
    packageName = "com.haqinpro.app",
    versionCode = 27,
    versionName = "3.0.1",
    debuggable = false,
    buildTags = "release-keys",
    buildFingerprint = "google/oriole/oriole:14/UQ1A/1:user/release-keys",
    buildModel = "Pixel 6",
    buildHardware = "oriole",
    buildProduct = "oriole",
    installerPackage = "com.android.vending",
    installerInitiator = null,
    installerIsPlay = true,
    signingSha256 = signingSha256,
    expectedSigningSha256 = expectedSigningSha256,
    apkPath = "/data/app/~~abc/com.haqinpro.app-1/base.apk",
    codeSourcePath = "/data/app/~~abc/com.haqinpro.app-1/base.apk",
    processInspectionAvailable = true,
)

const val CERT = "9f2c4d0b6f0d59f0a4b9c3e8d1f27a5c6b8e4d2f1a3c5e7b9d0f2a4c6e8b1d3f"
