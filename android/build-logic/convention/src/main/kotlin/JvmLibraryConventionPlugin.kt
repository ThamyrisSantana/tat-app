import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

/** A pure Kotlin module (no Android): compiles and tests on a plain JVM, which is fast. */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.jvm")
        extensions.configure<JavaPluginExtension> {
            sourceCompatibility = TatBuild.JAVA
            targetCompatibility = TatBuild.JAVA
        }
        extensions.configure<KotlinJvmProjectExtension> {
            compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
        }
        configureKover("jvm")
        // Android modules report the "debug" variant; this one names its JVM tests "debug" too,
        // so :app's whole-app report (koverXmlReportDebug) includes it.
        extensions.configure<KoverProjectExtension> {
            currentProject {
                createVariant("debug") {
                    add("jvm")
                }
            }
        }
        dependencies {
            add("testImplementation", libs.lib("junit"))
        }
    }
}
