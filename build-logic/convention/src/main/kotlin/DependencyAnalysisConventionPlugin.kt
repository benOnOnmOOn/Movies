import com.autonomousapps.DependencyAnalysisExtension
import com.autonomousapps.DependencyAnalysisSubExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.provider.Provider
import org.gradle.api.provider.ProviderConvertible
import org.gradle.kotlin.dsl.findByType

class DependencyAnalysisConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            val enablePlugin =
                providers.gradleProperty("movies.enableDependencyAnalysis")
                    .getOrElse("true").toBoolean()
            if (!enablePlugin) return

            pluginManager.apply("com.autonomousapps.dependency-analysis")
            extensions.findByType<DependencyAnalysisExtension>()?.issues {
                all { onAny { severity("fail") } }
            }

            extensions.findByType<DependencyAnalysisSubExtension>()?.apply {
                issues {
                    onUsedTransitiveDependencies {
                        exclude("co.touchlab:kermit-android-debug")
                        exclude("co.touchlab:kermit-core-android-debug")
                    }
                }
            }
        }
    }
}

fun Project.suppressUnusedDependencies(vararg dependencies: Any) {
    val identifiers = dependencies.map(::dependencyIdentifier).toTypedArray()
    extensions.findByType<DependencyAnalysisSubExtension>()?.issues {
        onUnusedDependencies { exclude(*identifiers) }
    }
}

private fun dependencyIdentifier(dependency: Any): String = when (dependency) {
    is String -> dependency

    is ProjectDependency -> dependency.path

    is ProviderConvertible<*> -> dependencyIdentifier(dependency.asProvider())

    is Provider<*> -> when (val value = dependency.get()) {
        is MinimalExternalModuleDependency -> value.module.toString()
        else -> error("Unsupported dependency provider value: $value")
    }

    else -> error("Unsupported dependency notation: $dependency")
}
