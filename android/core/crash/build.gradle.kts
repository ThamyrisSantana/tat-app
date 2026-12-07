// Crash reports through Sentry, without personal data. Only this module knows Sentry.
plugins {
    id("tat.android.library")
}

android {
    namespace = "br.vendas.app.crash"
}

dependencies {
    implementation(libs.sentry.android.core)
    implementation(libs.kotlinx.coroutines.core)
}
