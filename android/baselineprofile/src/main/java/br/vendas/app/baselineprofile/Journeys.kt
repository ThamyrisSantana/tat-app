package br.vendas.app.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.Until
import java.io.ByteArrayOutputStream
import java.util.regex.Pattern

/** The release app's id. Measurements run on the demo build, so no account is needed. */
internal const val PACKAGE_NAME = "app.tat"

private const val WAIT_MS = 10_000L

/** Tries per fling when the list's node goes stale between finding it and using it. */
private const val FLING_ATTEMPTS = 3

/** Longest line kept from a screen dump in an error message. */
private const val MAX_LINE = 200

/** Part of the screen width kept clear on each side of a swipe (Android's back gesture area). */
private const val EDGE_FRACTION = 5

// The bottom bar's tabs, by their TalkBack names in Portuguese or English.
// Only inside TAT: the launcher also has things named "Home".
private val HOME_TAB = By.pkg(PACKAGE_NAME).desc(Pattern.compile("Início|Home"))
private val CUSTOMERS_TAB = By.pkg(PACKAGE_NAME).desc(Pattern.compile("Clientes|Customers"))
private val CUSTOMERS_TAB_SELECTED = By.pkg(PACKAGE_NAME).desc(Pattern.compile("Clientes|Customers")).selected(true)

/** Waits until Início shows its bottom bar: the moment the seller can use the app. */
internal fun MacrobenchmarkScope.waitForHome() {
    check(device.wait(Until.hasObject(HOME_TAB), WAIT_MS)) { "Início did not appear. Screen:\n${screen()}" }
}

/** Opens Clientes from Início and scrolls the list down and back up. */
internal fun MacrobenchmarkScope.scrollCustomers() {
    val tab = device.wait(Until.findObject(CUSTOMERS_TAB), WAIT_MS) ?: error("Clientes tab not found. Screen:\n${screen()}")
    tab.click()
    // Início also scrolls: wait until Clientes is the selected tab, so the list found below is the customers'.
    device.wait(Until.hasObject(CUSTOMERS_TAB_SELECTED), WAIT_MS)
    device.waitForIdle()
    flingCustomers(Direction.DOWN)
    flingCustomers(Direction.UP)
}

/**
 * Flings the customer list, finding it again if Compose replaced its node after it was found
 * (the screen can redraw once its data loads, which makes the old node stale).
 */
private fun MacrobenchmarkScope.flingCustomers(direction: Direction) {
    repeat(FLING_ATTEMPTS) { attempt ->
        val list = device.wait(Until.findObject(By.scrollable(true)), WAIT_MS) ?: error("Customer list did not appear. Screen:\n${screen()}")
        try {
            list.setGestureMargin(device.displayWidth / EDGE_FRACTION)
            list.fling(direction)
            device.waitForIdle()
            return
        } catch (e: StaleObjectException) {
            if (attempt == FLING_ATTEMPTS - 1) throw e
            device.waitForIdle()
        }
    }
}

/** What is on the screen, as text, so a failed run shows why it got lost. */
private fun MacrobenchmarkScope.screen(): String = ByteArrayOutputStream().use { out ->
    device.dumpWindowHierarchy(out)
    out.toString(Charsets.UTF_8.name())
        .lineSequence()
        .joinToString("\n") { it.trim().take(MAX_LINE) }
}
