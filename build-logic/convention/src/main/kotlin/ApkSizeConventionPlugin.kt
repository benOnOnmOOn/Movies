import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.bz.movies.apksize.ARTIFACT_SEPARATOR
import com.bz.movies.apksize.ApkSizeReportTask
import com.bz.movies.apksize.dependencyKey
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.ArtifactCollection
import org.gradle.api.artifacts.Configuration
import org.gradle.api.artifacts.type.ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.register

class ApkSizeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.withPlugin("com.android.application") {
                extensions.configure<ApplicationAndroidComponentsExtension> {
                    onVariants(selector().withBuildType("release")) { variant ->
                        val runtime = variant.runtimeConfiguration
                        val classes = runtime.artifactsOfType("android-classes-jar")
                        val javaRes = runtime.artifactsOfType("android-java-res")
                        val jni = runtime.artifactsOfType("android-jni")
                        val assets = runtime.artifactsOfType("android-assets")
                        val keepRules = runtime.artifactsOfType("android-consumer-proguard-rules")
                        val variantName = variant.name.replaceFirstChar(Char::uppercase)
                        tasks.register<ApkSizeReportTask>("analyze${variantName}ApkSize") {
                            group = "verification"
                            description =
                                "Reports what each dependency adds to the ${variant.name} APK."
                            mappingFile.set(
                                variant.artifacts.get(SingleArtifact.OBFUSCATION_MAPPING_FILE)
                            )
                            apkDirectory.set(variant.artifacts.get(SingleArtifact.APK))
                            listOf(classes, javaRes, jni, assets, keepRules).forEach {
                                artifactFiles.from(it.artifactFiles)
                            }
                            classesArtifacts.set(classes.entries())
                            javaResArtifacts.set(javaRes.entries())
                            jniArtifacts.set(jni.entries())
                            assetsArtifacts.set(assets.entries())
                            keepRulesArtifacts.set(keepRules.entries())
                            rootComponent.set(runtime.incoming.resolutionResult.rootComponent)
                            reportFile.set(
                                layout.buildDirectory.file("reports/apk-size/${variant.name}.md")
                            )
                            htmlReportFile.set(
                                layout.buildDirectory.file("reports/apk-size/${variant.name}.html")
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun Configuration.artifactsOfType(type: String): ArtifactCollection =
    incoming.artifactView {
        lenient(true)
        attributes { attribute(ARTIFACT_TYPE_ATTRIBUTE, type) }
    }.artifacts

private fun ArtifactCollection.entries(): Provider<List<String>> =
    resolvedArtifacts.map { artifacts ->
        artifacts.map {
            it.id.componentIdentifier.dependencyKey() + ARTIFACT_SEPARATOR + it.file.absolutePath
        }
    }
