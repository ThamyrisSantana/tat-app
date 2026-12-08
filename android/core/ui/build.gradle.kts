// What the screens share beyond the design: texts (res/values*/strings.xml), loading states,
// error messages, formatting, WhatsApp, navigation routes and the payment sheet.
plugins {
    id("tat.android.library")
    id("tat.android.compose")
    id("tat.android.hilt")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "br.vendas.app.core.ui"
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:crash"))
    implementation(libs.kotlinx.serialization.json)

    testImplementation(project(":core:testing"))
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
}
