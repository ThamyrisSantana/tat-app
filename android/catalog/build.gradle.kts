// The component catalog: a small separate app that lists every @Preview of :core:designsystem
// with Showkase (search, groups, and each component also shown with large text, right to left
// and display scaling). The TAT version of a Storybook. It is a debug-only tool: it has no
// release build and the store app never includes it. See docs/adr/0023-component-catalog.md.
//   ./gradlew :catalog:assembleDebug   (or :catalog:installDebug on a phone with USB debugging)
plugins {
    alias(libs.plugins.android.application)
    id("tat.android.compose")
    alias(libs.plugins.ksp)
}

android {
    namespace = "br.vendas.app.catalog"

    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        // Installs beside TAT (app.tat) and its debug build (app.tat.debug).
        applicationId = "app.tat.catalog"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// Only the debug build exists: the previews' Showkase metadata is generated for the design
// system's debug build alone, and nothing here is meant for a store.
androidComponents {
    beforeVariants(selector().withBuildType("release")) { it.enable = false }
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(libs.activity.compose)
    implementation(libs.showkase)
    ksp(libs.showkase.processor)
}
