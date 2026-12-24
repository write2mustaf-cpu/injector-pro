import com.haqinpro.buildtools.encryptStringLiterals

plugins {
    id("com.android.library")
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.haqinpro.security"
    compileSdk = 35

    defaultConfig {
        minSdk = 24
        consumerProguardFiles("consumer-rules.pro")
    }
    buildFeatures {
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    lint {
        lintConfig = rootProject.file("lint.xml")
        abortOnError = true
        checkReleaseBuilds = true
        warningsAsErrors = true
    }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    implementation(project(":strings"))
    api(libs.kotlinx.coroutines.core)
    implementation(libs.androidx.core.ktx)
    // Keystore-backed preference storage; the keys never leave the Android Keystore.
    implementation(libs.androidx.security.crypto)
    // Play Integrity is optional at runtime: without a cloud project number the check
    // reports "unavailable" instead of failing.
    implementation(libs.play.integrity)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.org.json)
    testImplementation(libs.kotlinx.coroutines.test)
}

encryptStringLiterals(rootProject.extra["haqinStringKeyHex"] as String)
