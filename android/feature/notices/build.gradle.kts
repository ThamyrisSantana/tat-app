// "Avisos": the daily reminders received on this phone, marked read when the screen opens.
plugins {
    id("tat.android.feature")
}

android {
    namespace = "br.vendas.app.feature.notices"
}

dependencies {
    implementation(project(":core:reminders"))
}
