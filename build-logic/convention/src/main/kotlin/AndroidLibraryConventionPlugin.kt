import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.variant.LibraryAndroidComponentsExtension
import com.bz.movies.configureKotlinAndroid
import com.bz.movies.disableUnnecessaryAndroidTests
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.library")
//            pluginManager.apply("org.jetbrains.kotlin.android")
            pluginManager.apply("movies.android.lint")

            extensions.configure<LibraryExtension> {
                configureKotlinAndroid(this)
                namespace =
                    "com.bz.movies" + target.project.path.replace(':', '.').replace('-', '.')
            }
            extensions.configure<LibraryAndroidComponentsExtension> {
                disableUnnecessaryAndroidTests(target)
            }
        }
    }
}

fun Project.secrets(vararg names: String) {
    extensions.configure<LibraryExtension> {
        buildFeatures.buildConfig = true
        names.forEach { name ->
            val value = providers.gradleProperty(name)
                .orElse(providers.environmentVariable(name))
                .getOrElse("")
            defaultConfig.buildConfigField("String", name, "\"$value\"")
        }
    }
}
