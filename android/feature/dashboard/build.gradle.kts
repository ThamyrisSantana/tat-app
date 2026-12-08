plugins {
    id("tat.android.feature")
}

android {
    namespace = "br.vendas.app.feature.dashboard"
}

dependencies {
    // The bell's unread dot comes from the received reminders.
    implementation(project(":core:reminders"))
}
