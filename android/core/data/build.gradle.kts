// Data: the repository the screens use, the offline copy (Room), the queue of unsent writes
// (WorkManager), Supabase and demo mode. The Hilt wiring that picks demo or Supabase is in :app.
plugins {
    id("tat.android.library")
    id("tat.android.hilt")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.room)
}

android {
    namespace = "br.vendas.app.data"

    testOptions {
        // android.util.Log does nothing in unit tests instead of throwing, so failures can be tested.
        unitTests.isReturnDefaultValues = true
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    api(project(":core:domain"))

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.work.runtime.ktx)

    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.postgrest)
    implementation(libs.supabase.auth)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(project(":core:testing"))
    testImplementation(libs.kotlinx.coroutines.test)
}
