plugins {
    id("tat.android.feature")
}

android {
    namespace = "br.vendas.app.feature.settings"
}

dependencies {
    // The reminder switch and hour in Settings.
    implementation(project(":core:reminders"))
}
