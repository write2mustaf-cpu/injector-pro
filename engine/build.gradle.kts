import com.haqinpro.buildtools.encryptStringLiterals

plugins {
    id("com.android.library")
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.haqinpro.engine"
    compileSdk = 35

    lint {
        lintConfig = rootProject.file("lint.xml")
        abortOnError = true
        checkReleaseBuilds = true
        warningsAsErrors = true
    }

    defaultConfig {
        minSdk = 24
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    packaging {
        resources.excludes += setOf(
            "META-INF/*.kotlin_module",
            "META-INF/DEPENDENCIES",
            "META-INF/LICENSE*",
            "META-INF/NOTICE*",
            "META-INF/versions/9/OSGI-INF/MANIFEST.MF"
        )
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
    }
}

tasks.withType<Test>().configureEach {
    dependsOn(project(":payload").tasks.named("dexPayload"))
    systemProperty("payloadDexPath", rootProject.file("payload/build/dex/classes.dex").absolutePath)
    systemProperty("fixtureApkPath", rootProject.file("engine/src/test/resources/fixtures/fixture.apk").absolutePath)
    // Optional: a real large multi-dex APK used by LargeApkInjectionTest.
    val largeApk = project.findProperty("largeApkPath") as String?
        ?: rootProject.file("app/build/outputs/apk/debug/app-debug.apk").takeIf { it.exists() }?.absolutePath
    if (largeApk != null) systemProperty("largeApkPath", largeApk)
    systemProperty("splitsFixturePath", file("src/test/resources/fixtures/fixture-splits.apks").absolutePath)
    systemProperty(
        "obfuscatedFixturePath",
        file("src/test/resources/fixtures/fixture-obfuscated.apk").absolutePath,
    )
    systemProperty("kotlinFixturePath", file("src/test/resources/fixtures/fixture-kotlin.apk").absolutePath)
    maxHeapSize = "2g"
}

dependencies {
    implementation(project(":strings"))
    api(project(":core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)

    // DEX parsing / writing: pure JVM code that also runs on device.
    implementation(libs.smali.dexlib2) {
        exclude(group = "com.google.guava", module = "guava")
        exclude(group = "com.google.code.findbugs", module = "jsr305")
    }
    implementation(libs.guava)
    // APK signature schemes v1/v2/v3 + verifier.
    implementation(libs.apksig)

    // Optional silent install through Shizuku (a rooted shell also works without it).
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    testImplementation(libs.junit)
    // The payload classes are the real runtime parser; the contract test loads them on the JVM.
    testImplementation(project(":payload"))
    testImplementation(libs.truth)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.kotlinx.coroutines.core)
    androidTestImplementation(libs.androidx.junit)
}

encryptStringLiterals(rootProject.extra["haqinStringKeyHex"] as String)
