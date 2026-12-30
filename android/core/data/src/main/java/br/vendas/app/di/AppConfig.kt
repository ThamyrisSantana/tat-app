package br.vendas.app.di

/** Settings decided at build time, filled in by the app module from its BuildConfig. */
data class AppConfig(
    /** True when Supabase is not configured: sample data, no login. */
    val isDemo: Boolean,
    /** OAuth Web client ID for "Entrar com Google"; empty hides the button. */
    val googleWebClientId: String = "",
    /** RevenueCat's public key for Google Play; empty means TAT Pro cannot be bought in this build. */
    val revenueCatKey: String = "",
    /** The app's version name, shown in Settings. */
    val versionName: String = "",
)
