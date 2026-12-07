plugins {
    id("tat.android.feature")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "br.vendas.app.feature.purchases"
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
}
