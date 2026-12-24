plugins {
    id("com.android.library")
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.haqinpro.strings"
    compileSdk = 35

    defaultConfig {
        minSdk = 24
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

// The literal key every module decrypts with. It is public by construction: the key has to ship
// with the app to decode anything. The protection is against `strings` and casual static analysis.
androidComponents {
    onVariants { variant ->
        variant.buildConfigFields.put(
            "STRING_KEY",
            com.android.build.api.variant.BuildConfigField(
                "String",
                "\"${rootProject.extra["haqinStringKeyHex"]}\"",
                null,
            ),
        )
    }
}

dependencies {
    testImplementation(libs.junit)
    testImplementation(libs.truth)
}
