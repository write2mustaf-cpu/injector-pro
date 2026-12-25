import java.io.File
import java.util.Properties

plugins {
    `java-library`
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

java {
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
}

dependencies {
    compileOnly(files(androidJar))
    testImplementation("junit:junit:4.13.2")
}

tasks.jar {
    archiveBaseName.set("payload")
    destinationDirectory.set(layout.buildDirectory.dir("jar"))
    // The payload is injected verbatim: no Kotlin, no AndroidX, no external dependencies.
    manifest { attributes("Created-By" to "HaqinPro payload compiler") }
}

val dexDir = layout.buildDirectory.dir("dex")
val dexPayload = tasks.register<Exec>("dexPayload") {
    group = "build"
    description = "Compiles the injected runtime into a self-contained dex file."
    dependsOn(tasks.jar)
    val jarFile = tasks.jar.get().archiveFile.get().asFile
    inputs.file(jarFile)
    outputs.dir(dexDir)
    doFirst {
        val out = dexDir.get().asFile
        out.mkdirs()
        out.listFiles()?.forEach { it.delete() }
    }
    commandLine(
        javaExecutable.absolutePath,
        "-cp", File(buildTools, "lib/d8.jar").absolutePath,
        "com.android.tools.r8.D8",
        "--release",
        "--min-api", "24",
        "--output", dexDir.get().asFile.absolutePath,
        jarFile.absolutePath
    )
}
