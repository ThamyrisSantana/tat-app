plugins {
    id("tat.android.feature")
}

android {
    namespace = "br.vendas.app.feature.login"
}

dependencies {
    implementation(libs.credentials)
    implementation(libs.credentials.play.services.auth)
    implementation(libs.googleid)
}
