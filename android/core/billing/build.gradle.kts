// Buying TAT Pro: what the screens need from a store (prices, buy, restore) behind BillingSource.
// The plan itself never comes from here, only from the server (PlanRepository). See docs/adr/0025.
plugins {
    id("tat.android.library")
    id("tat.android.hilt")
}

android {
    namespace = "br.vendas.app.core.billing"
}
