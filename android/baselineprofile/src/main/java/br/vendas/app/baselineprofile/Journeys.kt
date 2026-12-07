package br.vendas.app.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import java.io.ByteArrayOutputStream
import java.util.regex.Pattern

/** The release app's id. Measurements run on the demo build, so no account is needed. */
internal const val PACKAGE_NAME = "app.tat"

private const val WAIT_MS = 10_000L

/** Longest line kept from a screen dump in an error message. */
private const val MAX_LINE = 200

/** Part of the screen width kept clear on each side of a swipe (Android's back gesture area). */
private const val EDGE_FRACTION = 5

// The bottom bar's tabs, by their TalkBack names in Portuguese or English.
// Only inside TAT: the launcher also has things named "Home".
private val HOME_TAB = By.pkg(PACKAGE_NAME).desc(Pattern.compile("Início|Home"))
private val CUSTOMERS_TAB = By.pkg(PACKAGE_NAME).desc(Pattern.compile("Clientes|Customers"))

/** Waits until Início shows its bottom bar: the moment the seller can use the app. */
internal fun MacrobenchmarkScope.waitForHome() {
    check(device.wait(Until.hasObject(HOME_TAB), WAIT_MS)) { "Início did not appear. Screen:\n${screen()}" }
}

/** Opens Clientes from Início and scrolls the list down and back up. */
internal fun MacrobenchmarkScope.scrollCustomers() {
    val tab = device.wait(Until.findObject(CUSTOMERS_TAB), WAIT_MS) ?: error("Clientes tab not found. Screen:\n${screen()}")
    tab.click()
    device.waitForIdle()
    val list = device.wait(Until.findObject(By.scrollable(true)), WAIT_MS) ?: error("Customer list did not appear. Screen:\n${screen()}")
    list.setGestureMargin(device.displayWidth / EDGE_FRACTION)
    list.fling(Direction.DOWN)
    device.waitForIdle()
    list.fling(Direction.UP)
    device.waitForIdle()
}

/** What is on the screen, as text, so a failed run shows why it got lost. */
private fun MacrobenchmarkScope.screen(): String = ByteArrayOutputStream().use { out ->
    device.dumpWindowHierarchy(out)
    out.toString(Charsets.UTF_8.name())
        .lineSequence()
        .filter { "text=\"\"" !in it || "content-desc=\"\"" !in it }
        .joinToString("\n") { it.trim().take(MAX_LINE) }
}
