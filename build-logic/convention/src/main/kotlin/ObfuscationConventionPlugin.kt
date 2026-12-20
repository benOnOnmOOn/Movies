import com.android.build.api.artifact.ScopedArtifact
import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.LibraryAndroidComponentsExtension
import com.android.build.api.variant.LibraryVariant
import com.android.build.api.variant.ScopedArtifacts
import com.bz.movies.obfuscation.ComposeLibraryMappingsTask
import com.bz.movies.obfuscation.EMBEDDED_MAPPING_DIR
import com.bz.movies.obfuscation.EmbedMappingAction
import com.bz.movies.obfuscation.GenerateConsumerRulesTask
import com.bz.movies.obfuscation.GenerateKotlinApiKeepRulesTask
import com.bz.movies.obfuscation.GenerateObfuscationRulesTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.type.ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE
import org.gradle.api.provider.Property
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.register

/**
 * `movies.obfuscation`
 *
 * - On an Android library: minifies and obfuscates its release build with R8 and embeds the
 *   resulting mapping in the classes jar (and so in the AAR) under [EMBEDDED_MAPPING_DIR].
 * - On an Android application: composes every embedded library mapping into the app's
 *   `mapping.txt`, so Crashlytics, Play and retrace see original library class names.
 */
class ObfuscationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.withPlugin("com.android.library") { configureLibrary() }
            pluginManager.withPlugin("com.android.application") { configureApplication() }
        }
    }
}

interface ObfuscationExtension {
    /** Keep public classes and their public/protected members un-renamed. Default: true. */
    val keepPublicApi: Property<Boolean>

    /**
     * Rename Kotlin `internal` (and private) declarations even though they are JVM public: the
     * public API is read from Kotlin metadata instead of `-keep public class *`. Default: true.
     */
    val obfuscateInternal: Property<Boolean>

    /**
     * Package R8 moves obfuscated classes into (`-repackageclasses`). Defaults to the module path,
     * e.g. `data.network` for `:data:network`. Set to "" to keep classes in their own packages.
     */
    val repackageClassesTo: Property<String>

    /** Strip `Log` calls, `printStackTrace()` and Kotlin's runtime null checks. Default: true. */
    val stripLogsAndChecks: Property<Boolean>
}

private fun Project.configureLibrary() {
    val extension = extensions.create<ObfuscationExtension>("obfuscation")
    extension.keepPublicApi.convention(true)
    extension.obfuscateInternal.convention(true)
    extension.repackageClassesTo.convention(
        path.removePrefix(":").replace(':', '.').replace('-', '.')
    )
    extension.stripLogsAndChecks.convention(true)

    val rules = tasks.register<GenerateObfuscationRulesTask>("generateObfuscationRules") {
        keepAllPublicClasses.set(
            extension.keepPublicApi.zip(extension.obfuscateInternal) { keep, internal ->
                keep &&
                    !internal
            }
        )
        repackageClassesTo.set(extension.repackageClassesTo)
        stripLogsAndChecks.set(extension.stripLogsAndChecks)
        rulesFile.set(layout.buildDirectory.file("generated/obfuscation/obfuscation-rules.pro"))
    }

    val consumerRules = tasks.register<GenerateConsumerRulesTask>(
        "generateObfuscationConsumerRules"
    ) {
        rulesFile.set(layout.buildDirectory.file("generated/obfuscation/consumer-rules.pro"))
    }

    extensions.configure<LibraryExtension> {
        buildTypes.named("release") {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            val moduleRules = file("proguard-rules.pro")
            if (moduleRules.exists()) proguardFiles(moduleRules)
        }
    }

    extensions.configure<LibraryAndroidComponentsExtension> {
        onVariants { variant ->
            if (!variant.isMinifyEnabled) return@onVariants
            variant.proguardFiles.add(rules.flatMap { it.rulesFile })
            variant.consumerProguardFiles.add(consumerRules.flatMap { it.rulesFile })
            if (extension.keepPublicApi.get() && extension.obfuscateInternal.get()) {
                registerKotlinApiKeepRules(variant)
            }

            val mapping = variant.artifacts.get(SingleArtifact.OBFUSCATION_MAPPING_FILE)
            val entryName = variant.namespace.map { "$EMBEDDED_MAPPING_DIR/$it.txt" }
            val r8TaskName = "minify${variant.name.replaceFirstChar(Char::uppercase)}WithR8"
            tasks.named { it == r8TaskName }.configureEach {
                doLast(EmbedMappingAction(mapping.map { it.asFile }, entryName))
            }
        }
    }
}

private fun Project.registerKotlinApiKeepRules(variant: LibraryVariant) {
    val variantName = variant.name.replaceFirstChar(Char::uppercase)
    val apiRules = tasks.register<GenerateKotlinApiKeepRulesTask>(
        "generate${variantName}KotlinApiKeepRules"
    ) {
        description = "Writes keep rules for the Kotlin public API of the ${variant.name} classes."
        rulesFile.set(
            layout.buildDirectory.file("generated/obfuscation/${variant.name}/kotlin-api-rules.pro")
        )
    }
    variant.artifacts.forScope(ScopedArtifacts.Scope.PROJECT)
        .use(apiRules)
        .toGet(
            ScopedArtifact.CLASSES,
            GenerateKotlinApiKeepRulesTask::classJars,
            GenerateKotlinApiKeepRulesTask::classDirectories
        )
    variant.proguardFiles.add(apiRules.flatMap { it.rulesFile })
}

private fun Project.configureApplication() {
    extensions.configure<ApplicationExtension> {
        // The embedded mappings are build metadata, never ship them in the APK.
        packaging.resources.excludes += "$EMBEDDED_MAPPING_DIR/**"
    }

    extensions.configure<ApplicationAndroidComponentsExtension> {
        onVariants { variant ->
            if (!variant.isMinifyEnabled) return@onVariants
            val classesJars = variant.runtimeConfiguration.incoming.artifactView {
                lenient(true)
                attributes { attribute(ARTIFACT_TYPE_ATTRIBUTE, "android-classes-jar") }
            }.files
            val variantName = variant.name.replaceFirstChar(Char::uppercase)
            val compose = tasks.register<ComposeLibraryMappingsTask>(
                "compose${variantName}LibraryMappings"
            ) {
                description =
                    "Adds the mappings embedded in obfuscated libraries to the ${variant.name} mapping."
                dependencyJars.from(classesJars)
            }
            variant.artifacts.use(compose)
                .wiredWithFiles(
                    ComposeLibraryMappingsTask::appMapping,
                    ComposeLibraryMappingsTask::composedMapping
                )
                .toTransform(SingleArtifact.OBFUSCATION_MAPPING_FILE)
        }
    }
}
