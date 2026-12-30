import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    id("tat.android.compose")
    id("tat.android.hilt")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kover)
    alias(libs.plugins.baselineprofile)
}

// Local settings come from android/local.properties (never committed):
//   supabase.url=https://<project>.supabase.co
//   supabase.anonKey=<anon public key>
//   google.webClientId=<Web client ID>.apps.googleusercontent.com   (optional: "Entrar com Google")
//   sentry.dsn=https://<key>@<org>.ingest.<region>.sentry.io/<project>   (optional: crash reports)
//   sentry.proguardUuid=<UUID>   (set by release.yml: ties the build to the R8 mapping it uploads)
//   revenuecat.apiKey=goog_...   (optional: selling TAT Pro; the public Google Play key, never a secret one)
//   release.storeFile=C:/chaves/tat-upload.jks
//   release.storePassword=...
//   release.keyAlias=tat-upload
//   release.keyPassword=...
// Without the Supabase settings the app runs in demo mode with sample data.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

/** Minimum line coverage of domain/ and data/ (Kover "core" variant), in percent. */
val coreMinCoverage = 80

fun buildConfigString(value: String): String = "\"" + value.replace("\"", "\\\"") + "\""

val releaseStoreFile: String? = localProperties.getProperty("release.storeFile")

// -Ptat.demo=true builds the public demo APK attached to GitHub releases: demo mode whatever
// local.properties says (no Supabase, Google sign-in or Sentry), installed as app.tat.demo
// beside the store app, and signed with the debug key, never the upload key.
val demoBuild = providers.gradleProperty("tat.demo").orNull == "true"

fun localSetting(key: String): String = if (demoBuild) "" else localProperties.getProperty(key, "")

// Whatever is built into the APK can be read by anyone, so only the public key may go in.
val revenueCatKey = localSetting("revenuecat.apiKey").also {
    require(it.isEmpty() || it.startsWith("goog_")) { "revenuecat.apiKey must be the public Google Play key (goog_...)" }
}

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
        versionCode = 37
        versionName = "0.13.4"

        testInstrumentationRunner = "br.vendas.app.HiltTestRunner"

        buildConfigField(
            "String",
            "SUPABASE_URL",
            buildConfigString(localSetting("supabase.url")),
        )
        buildConfigField(
            "String",
            "SUPABASE_ANON_KEY",
            buildConfigString(localSetting("supabase.anonKey")),
        )
        buildConfigField(
            "String",
            "GOOGLE_WEB_CLIENT_ID",
            buildConfigString(localSetting("google.webClientId")),
        )
        // Empty turns crash reporting off (demo builds, CI, UI tests).
        buildConfigField(
            "String",
            "REVENUECAT_API_KEY",
            buildConfigString(revenueCatKey),
        )
        buildConfigField(
            "String",
            "SENTRY_DSN",
            buildConfigString(localSetting("sentry.dsn")),
        )
        // Names the R8 mapping uploaded to Sentry for this build, so its stack traces are readable.
        // Empty when the build's mapping is not uploaded (any build outside release.yml).
        buildConfigField(
            "String",
            "SENTRY_PROGUARD_UUID",
            buildConfigString(localSetting("sentry.proguardUuid")),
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
            // Libraries bring a few native .so files (none of our code is native). Put their
            // symbol tables in the .aab so Play can read native crashes and ANRs, and stops
            // warning that the bundle has no debug symbols.
            ndk {
                debugSymbolLevel = "SYMBOL_TABLE"
            }
            if (demoBuild) {
                applicationIdSuffix = ".demo"
                versionNameSuffix = "-demo"
            }
            signingConfig = if (releaseStoreFile != null && !demoBuild) {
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

    // lintRelease also checks the code of the modules the app is built from.
    lint {
        checkDependencies = true
    }

    packaging {
        resources {
            excludes += listOf("/META-INF/**/LICENSE*", "/META-INF/NOTICE*", "/META-INF/native-image/**", "DebugProbesKt.bin")
        }
    }
}

// Compose compiler reports and the stability file (config/compose-stability.conf) are set for
// every module by the tat.android.compose convention plugin (build-logic).

// The Baseline Profile (the code the phone compiles ahead of time, so the app opens faster)
// comes from the :baselineprofile tests, generated on an emulator by the Performance workflow
// and committed in src/release/generated/baselineProfiles. Never generated during a normal build.
baselineProfile {
    automaticGenerationDuringBuild = false
}

// Unit test coverage (Kover), merged here from every module (the kover(project(...)) lines in
// dependencies). The "full" report covers the whole app; the "core" variant is the code that
// unit tests must cover: domain/ and data/ without the Supabase and Room adapters (those are
// checked by the database tests). CI fails when core drops below the minimum.
// Raise the minimum as tests are added, never lower it (see .claude/docs/testing.md).
kover {
    currentProject {
        createVariant("core") {
            add("debug")
        }
        createVariant("full") {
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

/** Every module, so the app links them and Kover merges their coverage. */
val appModules = listOf(
    ":core:domain",
    ":core:data",
    ":core:crash",
    ":core:designsystem",
    ":core:ui",
    ":core:reminders",
    ":core:updates",
    ":core:billing",
    ":feature:login",
    ":feature:dashboard",
    ":feature:customers",
    ":feature:purchases",
    ":feature:receipt",
    ":feature:receivables",
    ":feature:reports",
    ":feature:products",
    ":feature:notices",
    ":feature:settings",
    ":feature:plan",
)

dependencies {
    appModules.forEach {
        implementation(project(it))
        kover(project(it))
    }

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.navigation.compose)
    implementation(libs.androidx.hilt.viewmodel.compose)

    // The app builds the Supabase client and the Room databases (di/DataModule.kt).
    implementation(libs.room.runtime)
    implementation(libs.work.runtime.ktx)
    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.postgrest)
    implementation(libs.supabase.auth)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.kotlinx.serialization.json)
    // Installs the Baseline Profile (src/release/generated/baselineProfiles) on phones that
    // get the app outside the Play Store, such as the test APK.
    implementation(libs.profileinstaller)
    baselineProfile(project(":baselineprofile"))

    debugImplementation(libs.compose.ui.test.manifest)

    // RootViewModelTest, with the same helpers as the features' ViewModel tests.
    testImplementation(project(":core:testing"))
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
