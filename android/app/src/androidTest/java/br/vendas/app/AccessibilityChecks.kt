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
 * Google's accessibility checks on every click and text input, except one false alarm. Compose
 * reports only the part of a node that nothing else covers, so a list row that scrolls under the
 * floating navigation bar, the snackbar or the add button is measured by its uncovered slice (15dp
 * on Início after a new sale) and looks like a small touch target, although every row is 48dp or
 * more. Touch-target results are ignored for nodes inside a scrolling list; everything outside
 * lists, and every other check, still fails the test.
 */
fun ComposeTestRule.enableTatAccessibilityChecks() {
    enableAccessibilityChecks(
        AccessibilityValidator()
            .setRunChecksFromRootView(true)
            .setSuppressingResultMatcher(allOf(matchesCheck(TouchTargetSizeCheck::class.java), InsideScrollingList)),
    )
}

/** A result for a node that sits inside a scrolling list. */
private object InsideScrollingList : TypeSafeMatcher<AccessibilityViewCheckResult>() {
    override fun matchesSafely(result: AccessibilityViewCheckResult): Boolean {
        var parent: ViewHierarchyElement? = result.accessibilityHierarchyCheckResult.element?.parentView
        while (parent != null && parent.isScrollable != true) parent = parent.parentView
        return parent != null
    }

    override fun describeTo(description: Description) {
        description.appendText("a touch target inside a scrolling list")
    }
}
