import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.project

/**
 * A screen area (:feature:*): Compose screens with their Hilt ViewModels. A feature depends on
 * the core modules only, never on another feature; :app joins the features in its navigation.
 */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("tat.android.library")
        pluginManager.apply("tat.android.compose")
        pluginManager.apply("tat.android.hilt")
        dependencies {
            add("implementation", project(":core:domain"))
            add("implementation", project(":core:data"))
            add("implementation", project(":core:designsystem"))
            add("implementation", project(":core:ui"))

            add("implementation", libs.lib("androidx.hilt.viewmodel.compose"))
            add("implementation", libs.lib("lifecycle.viewmodel.compose"))
            add("implementation", libs.lib("lifecycle.runtime.compose"))
            add("implementation", libs.lib("navigation.compose"))
            add("implementation", libs.lib("activity.compose"))

            add("testImplementation", project(":core:testing"))
            add("testImplementation", libs.lib("kotlinx.coroutines.test"))
            add("testImplementation", libs.lib("turbine"))
        }
    }
}
