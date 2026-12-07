import com.android.build.api.dsl.CommonExtension
import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType

/** Android levels and Java version shared by every module (the app sets the same ones). */
object TatBuild {
    const val COMPILE_SDK = 37
    const val COMPILE_SDK_MINOR = 2
    const val MIN_SDK = 26
    const val TARGET_SDK = 37
    val JAVA = JavaVersion.VERSION_17
}

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.lib(alias: String): Provider<MinimalExternalModuleDependency> = findLibrary(alias).get()

/** SDK levels and Java 17 for an Android module. Compose 1.13 needs Android 37.1 or later. */
internal fun Project.configureAndroid(android: CommonExtension) {
    android.apply {
        compileSdk {
            version = release(TatBuild.COMPILE_SDK) {
                minorApiLevel = TatBuild.COMPILE_SDK_MINOR
            }
        }
        defaultConfig.minSdk = TatBuild.MIN_SDK
        compileOptions.sourceCompatibility = TatBuild.JAVA
        compileOptions.targetCompatibility = TatBuild.JAVA
    }
}

/**
 * Kover in every module, merged by :app (see its kover block). Each module has two report
 * variants made of its tested build variant ("debug" on Android, "jvm" in :core:domain), so :app
 * merges the same names from every module: "full" (the whole app) and "core" (narrowed to
 * domain/ and data/ by :app's filters, the report the coverage minimum checks).
 */
internal fun Project.configureKover(testedVariant: String) {
    pluginManager.apply("org.jetbrains.kotlinx.kover")
    extensions.configure<KoverProjectExtension> {
        currentProject {
            createVariant("core") {
                add(testedVariant)
            }
            createVariant("full") {
                add(testedVariant)
            }
        }
    }
}
