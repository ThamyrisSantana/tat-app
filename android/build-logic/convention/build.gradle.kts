plugins {
    `kotlin-dsl`
}

group = "br.vendas.app.buildlogic"

// The plugins themselves are on the build's classpath through android/build.gradle.kts
// ("apply false"); here they are only needed to compile against their APIs.
dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.compose.gradlePlugin)
    compileOnly(libs.kover.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("jvmLibrary") {
            id = "tat.jvm.library"
            implementationClass = "JvmLibraryConventionPlugin"
        }
        register("androidLibrary") {
            id = "tat.android.library"
            implementationClass = "AndroidLibraryConventionPlugin"
        }
        register("androidCompose") {
            id = "tat.android.compose"
            implementationClass = "AndroidComposeConventionPlugin"
        }
        register("androidHilt") {
            id = "tat.android.hilt"
            implementationClass = "AndroidHiltConventionPlugin"
        }
        register("androidFeature") {
            id = "tat.android.feature"
            implementationClass = "AndroidFeatureConventionPlugin"
        }
    }
}
