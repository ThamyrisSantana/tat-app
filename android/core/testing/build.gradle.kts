// Shared helpers for unit tests (fake repository, main dispatcher rule, texts by id). Used
// only as testImplementation, never shipped in the app.
plugins {
    id("tat.android.library")
}

android {
    namespace = "br.vendas.app.testing"
}

dependencies {
    api(project(":core:domain"))
    api(project(":core:data"))
    api(project(":core:ui"))
    api(project(":core:billing"))
    api(libs.junit)
    api(libs.kotlinx.coroutines.test)
}
