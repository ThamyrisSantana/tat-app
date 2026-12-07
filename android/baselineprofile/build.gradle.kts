// Startup and scrolling measurements (Macrobenchmark) and the Baseline Profile generator.
// They run on the release app (the "benchmarkRelease" and "nonMinifiedRelease" build types the
// Baseline Profile plugin adds to :app), in demo mode, on an emulator in the Performance workflow.
// Never on the owner's PC: the emulator freezes it.
plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.baselineprofile)
}

android {
    namespace = "br.vendas.app.baselineprofile"

    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        // Macrobenchmark needs Android 9 or later; profiles are generated on Android 13+.
        minSdk = 28
        targetSdk = 37
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    targetProjectPath = ":app"
}

baselineProfile {
    useConnectedDevices = true
}

dependencies {
    implementation(libs.junit)
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.runner)
    implementation(libs.benchmark.macro.junit4)
}
