pluginManagement {
    // Convention plugins shared by the modules (tat.android.library, tat.android.feature, ...).
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "vendas-app"

// Modules (see docs/adr/0014-modules.md): the app joins the features; a feature uses the
// core modules and never another feature.
include(":app")
include(":baselineprofile")
// The design system's component catalog (Showkase), a separate debug-only app; see docs/adr/0023.
include(":catalog")
include(":core:domain")
include(":core:data")
include(":core:crash")
include(":core:designsystem")
include(":core:ui")
include(":core:reminders")
include(":core:updates")
include(":core:billing")
include(":core:testing")
include(":feature:login")
include(":feature:dashboard")
include(":feature:customers")
include(":feature:purchases")
include(":feature:receipt")
include(":feature:receivables")
include(":feature:reports")
include(":feature:products")
include(":feature:settings")
include(":feature:notices")
include(":feature:plan")
