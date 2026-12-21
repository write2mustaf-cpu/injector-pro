import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.kotlin.jvm)
}

val sdkDir: String = run {
    val props = Properties()
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { props.load(it) }
    props.getProperty("sdk.dir") ?: System.getenv("ANDROID_HOME") ?: System.getenv("ANDROID_SDK_ROOT")
    ?: error("sdk.dir missing in local.properties")
}
val androidJar = File(sdkDir, "platforms/android-35/android.jar")
val buildTools = File(sdkDir, "build-tools/35.0.0")
val javaExecutable = File(System.getProperty("java.home"), "bin/java")

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

sourceSets {
    main {
        kotlin.setSrcDirs(listOf(rootProject.file("fixtures/kotlin")))
    }
}

dependencies {
    compileOnly(files(androidJar))
    implementation(kotlin("stdlib"))
}

/**
 * Shrinks the Kotlin activity and the stdlib bits it needs into one dex, so the fixture behaves
 * like a minified Kotlin app instead of shipping the whole runtime.
 */
val dexFixture = tasks.register<Exec>("dexFixture") {
    group = "build"
    description = "Builds the Kotlin fixture dex (R8, minified)."
    dependsOn(tasks.jar)
    val jar = tasks.jar.get().archiveFile.get().asFile
    val stdlib = configurations.named("runtimeClasspath").get().files
    val outDir = layout.buildDirectory.dir("dex")
    inputs.file(jar)
    inputs.files(stdlib)
    outputs.dir(outDir)
    doFirst {
        val out = outDir.get().asFile
        out.mkdirs()
        out.listFiles()?.forEach { it.delete() }
        val args = mutableListOf(
            javaExecutable.absolutePath,
            "-cp", File(buildTools, "lib/d8.jar").absolutePath,
            "com.android.tools.r8.R8",
            "--release",
            "--min-api", "24",
            "--lib", androidJar.absolutePath,
            "--pg-conf", rootProject.file("fixtures/kotlin-fixture.pro").absolutePath,
            "--output", out.absolutePath,
            jar.absolutePath,
        )
        args += stdlib.map { it.absolutePath }
        commandLine(args)
    }
}

tasks.named("build") { dependsOn(dexFixture) }
