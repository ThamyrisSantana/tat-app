package br.vendas.app

import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResultUtils.matchesCheck
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityViewCheckResult
import com.google.android.apps.common.testing.accessibility.framework.checks.TouchTargetSizeCheck
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityValidator
import com.google.android.apps.common.testing.accessibility.framework.uielement.ViewHierarchyElement
import org.hamcrest.CoreMatchers.allOf
import org.hamcrest.Description
import org.hamcrest.TypeSafeMatcher

/**
 * Google's accessibility checks on every click and text input, except one false alarm: a row that
 * the edge of a scrolling list cuts (only its top shows at the bottom of the screen) is measured by
 * its visible slice, so it looks smaller than 48dp although the whole row is 48dp or more.
 */
fun ComposeTestRule.enableTatAccessibilityChecks() {
    enableAccessibilityChecks(
        AccessibilityValidator()
            .setRunChecksFromRootView(true)
            .setSuppressingResultMatcher(allOf(matchesCheck(TouchTargetSizeCheck::class.java), CutByScrollingListEdge)),
    )
}

/** A result for an element whose visible bounds end exactly at the top or bottom edge of a scrolling ancestor. */
private object CutByScrollingListEdge : TypeSafeMatcher<AccessibilityViewCheckResult>() {
    override fun matchesSafely(result: AccessibilityViewCheckResult): Boolean {
        val element: ViewHierarchyElement = result.accessibilityHierarchyCheckResult.element ?: return false
        var list: ViewHierarchyElement? = element.parentView
        while (list != null && list.isScrollable != true) list = list.parentView
        return list != null &&
            (element.boundsInScreen.bottom >= list.boundsInScreen.bottom || element.boundsInScreen.top <= list.boundsInScreen.top)
    }

    override fun describeTo(description: Description) {
        description.appendText("a touch target cut by the edge of a scrolling list")
    }
}
