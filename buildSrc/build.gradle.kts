plugins {
    `kotlin-dsl`
}

repositories {
    google()
    maven("https://maven-central.storage-download.googleapis.com/maven2/")
    mavenCentral()
}

configurations.all {
    resolutionStrategy {
        // AGP would otherwise drag javapoet 1.10 into this classloader, which is a parent of the
        // plugins' classloader and therefore hides the 1.13 that Hilt and Room processors need.
        force("com.squareup:javapoet:1.13.0")
    }
}

dependencies {
    // The instrumentation factory must implement an AGP interface, so AGP has to be loadable from
    // this classloader. It is the same 8.9.2 the catalog pins for the build itself.
    implementation("com.android.tools.build:gradle:8.9.2")
    implementation("org.ow2.asm:asm:9.7.1")
    implementation("org.ow2.asm:asm-commons:9.11.1")
}
