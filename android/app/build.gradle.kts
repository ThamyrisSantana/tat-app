import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
    alias(libs.plugins.kover)
    alias(libs.plugins.baselineprofile)
}

// Local settings come from android/local.properties (never committed):
//   supabase.url=https://<project>.supabase.co
//   supabase.anonKey=<anon public key>
//   google.webClientId=<Web client ID>.apps.googleusercontent.com   (optional: "Entrar com Google")
//   sentry.dsn=https://<key>@<org>.ingest.<region>.sentry.io/<project>   (optional: crash reports)
//   release.storeFile=C:/chaves/tat-upload.jks
//   release.storePassword=...
//   release.keyAlias=tat-upload
//   release.keyPassword=...
// Without the Supabase settings the app runs in demo mode with sample data.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

/** Minimum line coverage of domain/ and data/ (Kover "core" variant), in percent. Target: 80. */
val coreMinCoverage = 71

fun buildConfigString(value: String): String = "\"" + value.replace("\"", "\\\"") + "\""

val releaseStoreFile: String? = localProperties.getProperty("release.storeFile")

android {
    namespace = "br.vendas.app"

    // Compose 1.13 requires compiling against Android 37.1 or later.
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "app.tat"
        minSdk = 26
        targetSdk = 37
        versionCode = 28
        versionName = "0.9.0"

        testInstrumentationRunner = "br.vendas.app.HiltTestRunner"

        buildConfigField(
            "String",
            "SUPABASE_URL",
            buildConfigString(localProperties.getProperty("supabase.url", "")),
        )
        buildConfigField(
            "String",
            "SUPABASE_ANON_KEY",
            buildConfigString(localProperties.getProperty("supabase.anonKey", "")),
        )
        buildConfigField(
            "String",
            "GOOGLE_WEB_CLIENT_ID",
            buildConfigString(localProperties.getProperty("google.webClientId", "")),
        )
        // Empty turns crash reporting off (demo builds, CI, UI tests).
        buildConfigField(
            "String",
            "SENTRY_DSN",
            buildConfigString(localProperties.getProperty("sentry.dsn", "")),
        )
    }

    signingConfigs {
        if (releaseStoreFile != null) {
            create("release") {
                storeFile = file(releaseStoreFile)
                storePassword = localProperties.getProperty("release.storePassword")
                keyAlias = localProperties.getProperty("release.keyAlias")
                keyPassword = localProperties.getProperty("release.keyPassword")
            }
        }
    }

    buildTypes {
        // Debug builds (UI tests, Android Studio runs) install beside the real app instead of
        // replacing it, so a test run on the owner's phone never wipes the TAT she uses.
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (releaseStoreFile != null) {
                signingConfigs.getByName("release")
            } else {
                // No release key yet: sign with the debug key so the build can be installed
                // for testing. Create a release key before sharing the app (see README).
                logger.warn("Release build is signed with the DEBUG key: set release.* in local.properties.")
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Only the app's own languages: the libraries' texts in ~80 other languages are dropped.
    androidResources {
        localeFilters += listOf("pt", "en")
        // Lists pt-BR and en in Android 13+ "App languages" (res/resources.properties names the default).
        generateLocaleConfig = true
    }

    packaging {
        resources {
            excludes += listOf("/META-INF/**/LICENSE*", "/META-INF/NOTICE*", "/META-INF/native-image/**", "DebugProbesKt.bin")
        }
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

// Compose compiler reports (which composables can skip recomposition, which classes are
// stable), written to app/build/compose-reports/ only when asked: ./gradlew assembleRelease
// -PcomposeReports. CI asks for them and sums them up in the job summary. Classes from other
// libraries that never change are declared stable in compose-stability.conf.
composeCompiler {
    stabilityConfigurationFiles.add(layout.projectDirectory.file("compose-stability.conf"))
    if (providers.gradleProperty("composeReports").isPresent) {
        reportsDestination = layout.buildDirectory.dir("compose-reports")
        metricsDestination = layout.buildDirectory.dir("compose-reports")
    }
}

// The reports are not outputs of the compile task, so a compile restored from the build cache
// (a PR that changes no Kotlin) would leave them missing. Compile for real when they are asked for.
if (providers.gradleProperty("composeReports").isPresent) {
    tasks.withType<KotlinCompile>().configureEach {
        outputs.doNotCacheIf("Compose compiler reports are written outside the task outputs") { true }
    }
}

// The Baseline Profile (the code the phone compiles ahead of time, so the app opens faster)
// comes from the :baselineprofile tests, generated on an emulator by the Performance workflow
// and committed in src/release/generated/baselineProfiles. Never generated during a normal build.
baselineProfile {
    automaticGenerationDuringBuild = false
}

// Unit test coverage (Kover). The "debug" report covers the whole app; the "core" variant is
// the code that unit tests must cover: domain/ and data/ without the Supabase and Room adapters
// (those are checked by the database tests). CI fails when core drops below the minimum.
// Raise the minimum as tests are added, never lower it (see .claude/docs/testing.md).
kover {
    currentProject {
        createVariant("core") {
            add("debug")
        }
    }
    reports {
        filters {
            excludes {
                // Code written by Hilt, Room, Compose and the Android build, and the screens
                // themselves (composables are checked by the UI tests on the emulator).
                classes(
                    "*.BuildConfig",
                    "*.R",
                    "*.R$*",
                    "*Hilt_*",
                    "*_Factory",
                    "*_Factory$*",
                    "*_MembersInjector",
                    "*_HiltModules*",
                    "*_GeneratedInjector",
                    "*_Impl",
                    "*_Impl$*",
                    "*ComposableSingletons*",
                    "hilt_aggregated_deps.*",
                    "dagger.hilt.internal.*",
                )
                annotatedBy("androidx.compose.runtime.Composable", "androidx.compose.ui.tooling.preview.Preview")
            }
        }
        variant("core") {
            filters {
                includes {
                    packages("br.vendas.app.domain", "br.vendas.app.data")
                }
                excludes {
                    packages("br.vendas.app.data.supabase", "br.vendas.app.data.local")
                }
            }
            verify {
                rule("domain and data line coverage") {
                    minBound(coreMinCoverage)
                }
            }
        }
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.navigation.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.viewmodel.compose)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.work.runtime.ktx)

    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.postgrest)
    implementation(libs.supabase.auth)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.credentials)
    implementation(libs.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.sentry.android.core)
    // Installs the Baseline Profile (src/release/generated/baselineProfiles) on phones that
    // get the app outside the Play Store, such as the test APK.
    implementation(libs.profileinstaller)
    baselineProfile(project(":baselineprofile"))

    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    // Accessibility Test Framework checks (labels, touch targets, contrast) on every test action.
    androidTestImplementation(libs.compose.ui.test.junit4.accessibility)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.hilt.android.testing)
    kspAndroidTest(libs.hilt.compiler)
}
