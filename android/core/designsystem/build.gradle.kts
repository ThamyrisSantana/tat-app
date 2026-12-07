// The look of the app: colours, type, fonts and the shared components (cards, rows, dialogs,
// charts). Knows nothing about sales data, so it rebuilds only when the design changes.
plugins {
    id("tat.android.library")
    id("tat.android.compose")
}

android {
    namespace = "br.vendas.app.core.designsystem"
}

dependencies {
    implementation(project(":core:domain"))
}
