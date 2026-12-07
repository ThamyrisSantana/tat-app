import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/** An Android library module (Kotlin is built into AGP 9, so no Kotlin plugin is applied). */
class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.library")
        extensions.configure<LibraryExtension> {
            configureAndroid(this)
            // A library has no targetSdk of its own; lint checks it as the app runs it (for
            // example, POST_NOTIFICATIONS is a runtime permission from Android 13).
            lint.targetSdk = TatBuild.TARGET_SDK
        }
        configureKover("debug")
        dependencies {
            add("testImplementation", libs.lib("junit"))
        }
    }
}
