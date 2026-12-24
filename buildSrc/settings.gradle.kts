// buildSrc is a separate build: it does not inherit the root pluginManagement repositories, so the
// `kotlin-dsl` plugin and the Kotlin plugin it pins would come from the Gradle plugin portal, which
// proxies Maven Central and answers 429 on shared CI egress. Pin the mirror first, like the root.
pluginManagement {
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}
