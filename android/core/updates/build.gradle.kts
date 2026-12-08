// "Atualização disponível": asks Google Play whether a newer TAT exists, downloads it inside
// the app (Play In-App Updates, flexible flow) and offers to restart. See docs/adr/0017.
plugins {
    id("tat.android.library")
    id("tat.android.compose")
    id("tat.android.hilt")
}

android {
    namespace = "br.vendas.app.core.updates"
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(libs.play.app.update)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
}
