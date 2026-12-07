// The daily charge reminder: its on/off and hour (Settings), the WorkManager job that counts
// today's and late installments from the local copy, and the notification (no customer names).
plugins {
    id("tat.android.library")
    id("tat.android.hilt")
}

android {
    namespace = "br.vendas.app.core.reminders"
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:ui"))
    implementation(libs.work.runtime.ktx)

    testImplementation(libs.kotlinx.coroutines.test)
}
