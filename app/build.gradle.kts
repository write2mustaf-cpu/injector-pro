import com.haqinpro.buildtools.encryptStringLiterals
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.util.Properties

plugins {
    id("com.android.application")
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

val payloadAssetsDir = layout.buildDirectory.dir("generated/payloadAssets")

val appVersionCode = rootProject.extra["haqinVersionCode"] as Int
val appVersionName = rootProject.extra["haqinVersionName"] as String

val releaseProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val releaseStoreFile: File? = releaseProps.getProperty("storeFile")?.let { rootProject.file(it) }

// Public demo key committed on purpose so CI and every clone produce the same certificate.
// It is not a secret and must not be used for a Play Store upload; override it with
// keystore.properties (storeFile/storePassword/keyAlias/keyPassword) for a private key.
val buildKeyStore = rootProject.file("keystore/haqin-build.p12")
val buildKeyAlias = "haqin"
val buildKeyPassword = "haqinbuild"

// The signature check compares the running certificate with a fingerprint compiled into the APK.
// Deriving it from the keystore that signs the variant keeps the check honest for debug builds,
// whose certificate differs from the release one.
fun certificateSha256(storeFile: File?, storePassword: String?, alias: String?): String {
    if (storeFile == null || !storeFile.isFile || storePassword == null || alias == null) return ""
    return runCatching {
        val keyStore = KeyStore.getInstance("PKCS12")
        storeFile.inputStream().use { keyStore.load(it, storePassword.toCharArray()) }
        val certificate = keyStore.getCertificate(alias) ?: return ""
        MessageDigest.getInstance("SHA-256")
            .digest(certificate.encoded)
            .joinToString("") { "%02x".format(it) }
    }.getOrDefault("")
}

// Play Integrity needs a Google Cloud project number and an endpoint that decrypts the token.
// Both are optional: without them the layer reports "unavailable", never a pass.
val playIntegrityProject = (project.findProperty("haqin.playIntegrityProject") as String?)?.toLongOrNull() ?: 0L
val attestationUrl = (project.findProperty("haqin.attestationUrl") as String?) ?: ""
val strictSecurity = (project.findProperty("haqin.strictSecurity") as String?)?.toBoolean() ?: false
// Certificate pins for the attestation endpoint: "host=spkiSha256[,spkiSha256];host2=...".
// Empty means "no pinning", which the security report shows as a warning, never as a pass.
val tlsPins = (project.findProperty("haqin.tlsPins") as String?)?.trim().orEmpty()
// Play App Signing re-signs uploads with Google's key, so a build that ships through Play must pin
// the distribution certificate, not the upload one. -Phaqin.certSha256 overrides the derived value.
val certSha256Override = (project.findProperty("haqin.certSha256") as String?)?.trim()?.lowercase()?.takeIf { it.length == 64 }

val stringKeyHex = rootProject.extra["haqinStringKeyHex"] as String

fun com.android.build.api.dsl.ApplicationBuildType.securityFields(derivedCertSha256: String) {
    buildConfigField("String", "SECURITY_CERT_SHA256", "\"${certSha256Override ?: derivedCertSha256}\"")
    buildConfigField("long", "SECURITY_PLAY_INTEGRITY_PROJECT", "${playIntegrityProject}L")
    buildConfigField("String", "SECURITY_ATTESTATION_URL", "\"$attestationUrl\"")
    buildConfigField("boolean", "SECURITY_STRICT", "$strictSecurity")
    buildConfigField("String", "SECURITY_STRING_KEY", "\"$stringKeyHex\"")
    buildConfigField("String", "SECURITY_TLS_PINS", "\"$tlsPins\"")
}

android {
    namespace = "com.haqinpro.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.haqinpro.app"
        minSdk = 24
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName
        androidResources.localeFilters += setOf("ar", "en", "ru", "tr")
        vectorDrawables.useSupportLibrary = true
        // The language is switched inside the app, so every locale must ship in the base APK
        // instead of arriving as a Play language split.
        bundle.language.enableSplit = false
    }

    signingConfigs {
        // Every shipped APK needs v1 + v2 + v3, and the certificate must stay identical
        // between releases or Android refuses to upgrade an installed copy.
        getByName("debug") {
            storeFile = buildKeyStore
            storePassword = buildKeyPassword
            keyAlias = buildKeyAlias
            keyPassword = buildKeyPassword
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
        create("release") {
            storeFile = releaseStoreFile ?: buildKeyStore
            storePassword = releaseProps.getProperty("storePassword") ?: buildKeyPassword
            keyAlias = releaseProps.getProperty("keyAlias") ?: buildKeyAlias
            keyPassword = releaseProps.getProperty("keyPassword") ?: buildKeyPassword
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            isMinifyEnabled = false
            val debugSigning = signingConfigs.getByName("debug")
            securityFields(
                certificateSha256(debugSigning.storeFile, debugSigning.storePassword, debugSigning.keyAlias),
            )
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val rel = signingConfigs.getByName("release")
            val effective = if (rel.storeFile != null) rel else signingConfigs.getByName("debug")
            signingConfig = effective
            securityFields(
                certificateSha256(effective.storeFile, effective.storePassword, effective.keyAlias),
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
    kotlinOptions {
        jvmTarget = "17"
        // FlowRow (chips that wrap instead of clipping) is stable in behaviour, still flagged.
        freeCompilerArgs += "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    sourceSets.getByName("main").assets.srcDir(payloadAssetsDir)
    packaging {
        resources.excludes += setOf(
            "META-INF/*.kotlin_module",
            "META-INF/DEPENDENCIES",
            "META-INF/LICENSE*",
            "META-INF/NOTICE*",
            "META-INF/AL2.0",
            "META-INF/LGPL2.1",
            "META-INF/versions/9/OSGI-INF/MANIFEST.MF"
        )
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
    }
    lint {
        lintConfig = rootProject.file("lint.xml")
        abortOnError = true
        checkReleaseBuilds = true
        warningsAsErrors = true
    }
}

// The Compose test manifest ships with the debug variant only, so release unit tests cannot
// launch a ComponentActivity. They add no coverage, so the variant's unit tests are switched off
// instead of shipping a manifest that only tests need.
androidComponents {
    beforeVariants(selector().withBuildType("release")) { variant ->
        variant.enableUnitTest = false
    }
}

encryptStringLiterals(rootProject.extra["haqinStringKeyHex"] as String)


dependencies {
    implementation(project(":core"))
    implementation(project(":engine"))
    implementation(project(":security"))
    implementation(project(":strings"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.splashscreen)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.foundation)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.security.crypto)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.hilt.work)
    ksp(libs.hilt.ext.compiler)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    coreLibraryDesugaring(libs.desugar.jdk.libs)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.hilt.android.testing)
    testImplementation(project(":payload"))
    kspTest(libs.hilt.compiler)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}

// The injected runtime is compiled to dex by :payload and shipped as an asset.
evaluationDependsOn(":payload")
val syncPayloadDex = tasks.register<Sync>("syncPayloadDex") {
    dependsOn(project(":payload").tasks.named("dexPayload"))
    from(project(":payload").layout.buildDirectory.dir("dex"))
    include("classes.dex")
    into(payloadAssetsDir)
    rename { "payload.dex" }
}
tasks.named("preBuild") { dependsOn(syncPayloadDex) }
