// Buying TAT Pro: what the screens need from a store (prices, buy, restore) behind BillingSource,
// answered by Google Play through RevenueCat. The Hilt wiring that picks the store is in :app.
// The plan itself never comes from here, only from the server (PlanRepository). See docs/adr/0025.
plugins {
    id("tat.android.library")
}

android {
    namespace = "br.vendas.app.core.billing"
}

dependencies {
    implementation(libs.revenuecat.purchases)
    implementation(libs.kotlinx.coroutines.core)
}
