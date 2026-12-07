package br.vendas.app.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records which code the app runs while it opens and while the seller scrolls her customers.
 * That list becomes the Baseline Profile: Android compiles it ahead of time at install, so
 * those paths do not start slow (interpreted) on the first runs.
 *
 * Generate it with the Performance workflow (an emulator on GitHub), never on the owner's PC.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = PACKAGE_NAME, includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait()
        waitForHome()
        scrollCustomers()
    }
}
