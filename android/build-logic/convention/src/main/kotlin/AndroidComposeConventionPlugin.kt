import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies
import org.jetbrains.kotlin.compose.compiler.gradle.ComposeCompilerGradlePluginExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

/**
 * Jetpack Compose for an Android module (library or app). Every module reads the same
 * android/config/compose-stability.conf. With -PcomposeReports (CI), the compiler's stability
 * reports go to android/build/compose-reports/<module>/, summed up by scripts/compose-report.mjs.
 * The reports are not outputs of the compile task, so a compile restored from the build cache
 * (a change with no Kotlin in that module) would leave them missing: with -PcomposeReports the
 * compile is never taken from the cache.
 */
class AndroidComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
        extensions.getByType(CommonExtension::class.java).buildFeatures.compose = true
        extensions.configure(ComposeCompilerGradlePluginExtension::class.java) {
            stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("config/compose-stability.conf"))
            if (providers.gradleProperty("composeReports").isPresent) {
                val folder = rootProject.layout.buildDirectory.dir("compose-reports/" + path.removePrefix(":").replace(':', '-'))
                reportsDestination.set(folder)
                metricsDestination.set(folder)
            }
        }
        if (providers.gradleProperty("composeReports").isPresent) {
            tasks.withType(KotlinCompile::class.java).configureEach {
                outputs.doNotCacheIf("Compose compiler reports are written outside the task outputs") { true }
            }
        }
        dependencies {
            val bom = platform(libs.lib("compose.bom"))
            add("implementation", bom)
            add("implementation", libs.lib("compose.ui"))
            add("implementation", libs.lib("compose.ui.tooling.preview"))
            add("implementation", libs.lib("compose.material3"))
            add("debugImplementation", libs.lib("compose.ui.tooling"))
        }
    }
}
