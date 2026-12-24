pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Google's official mirror of Maven Central. Central rate-limits shared CI egress with
        // HTTP 429, and a failed artifact download should not fail the build.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}

rootProject.name = "HaqinPro"
include(":app", ":core", ":engine", ":payload", ":security", ":strings", ":fixtures-kotlin")
