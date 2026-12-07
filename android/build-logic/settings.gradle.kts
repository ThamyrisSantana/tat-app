// Convention plugins: the build settings every module shares (Android SDK levels, Java 17,
// Compose, Hilt, Kover), written once here instead of copied into each build.gradle.kts.
// Included by android/settings.gradle.kts with includeBuild("build-logic").
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "build-logic"
include(":convention")
