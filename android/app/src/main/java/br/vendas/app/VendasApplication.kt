package br.vendas.app

import android.app.Application
import br.vendas.app.ui.common.AppText
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class VendasApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppText.init(this)
    }
}
