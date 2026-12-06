package br.vendas.app

import android.app.Application
import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import androidx.test.runner.AndroidJUnitRunner
import br.vendas.app.ui.common.AppText
import dagger.hilt.android.testing.HiltTestApplication

/**
 * Runs instrumented tests with Hilt's test application, so test modules can replace real ones.
 * The flows look for the Portuguese texts, so the app runs in pt-BR whatever the device's language.
 */
class HiltTestRunner : AndroidJUnitRunner() {
    override fun newApplication(classLoader: ClassLoader?, className: String?, context: Context?): Application =
        super.newApplication(classLoader, HiltTestApplication::class.java.name, context)

    // HiltTestApplication replaces VendasApplication, so do what its onCreate does.
    override fun callApplicationOnCreate(app: Application) {
        super.callApplicationOnCreate(app)
        AppText.init(app)
    }

    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            targetContext.getSystemService(LocaleManager::class.java).applicationLocales =
                LocaleList.forLanguageTags("pt-BR")
        }
    }
}
