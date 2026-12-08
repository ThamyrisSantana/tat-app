package br.vendas.app

import android.app.Application
import br.vendas.app.crash.CrashReporting
import br.vendas.app.ui.common.AppText
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class VendasApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashReporting.start(
            this,
            dsn = BuildConfig.SENTRY_DSN,
            environment = BuildConfig.BUILD_TYPE,
            proguardUuid = BuildConfig.SENTRY_PROGUARD_UUID,
        )
        AppText.init(this)
    }
}
