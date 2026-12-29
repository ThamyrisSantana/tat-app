plugins {
    id("tat.android.feature")
}

android {
    namespace = "br.vendas.app.feature.plan"
}

dependencies {
    // Prices, buying and restoring.
    implementation(project(":core:billing"))
}
