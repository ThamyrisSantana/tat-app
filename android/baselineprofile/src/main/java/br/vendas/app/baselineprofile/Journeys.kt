package br.vendas.app.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

/** The release app's id. Measurements run on the demo build, so no account is needed. */
internal const val PACKAGE_NAME = "app.tat"

private const val WAIT_MS = 10_000L

/** Part of the screen width kept clear on each side of a swipe (Android's back gesture area). */
private const val EDGE_FRACTION = 5

// The bottom bar's tabs, by their TalkBack names in Portuguese or English.
private val HOME_TAB = By.desc(Pattern.compile("Início|Home"))
private val CUSTOMERS_TAB = By.desc(Pattern.compile("Clientes|Customers"))

/** Waits until Início shows its bottom bar: the moment the seller can use the app. */
internal fun MacrobenchmarkScope.waitForHome() {
    check(device.wait(Until.hasObject(HOME_TAB), WAIT_MS)) { "Início did not appear" }
}

/** Opens Clientes from Início and scrolls the list down and back up. */
internal fun MacrobenchmarkScope.scrollCustomers() {
    val tab = device.wait(Until.findObject(CUSTOMERS_TAB), WAIT_MS) ?: error("Clientes tab not found")
    tab.click()
    device.waitForIdle()
    val list = device.wait(Until.findObject(By.scrollable(true)), WAIT_MS) ?: error("Customer list did not appear")
    list.setGestureMargin(device.displayWidth / EDGE_FRACTION)
    list.fling(Direction.DOWN)
    device.waitForIdle()
    list.fling(Direction.UP)
    device.waitForIdle()
}
