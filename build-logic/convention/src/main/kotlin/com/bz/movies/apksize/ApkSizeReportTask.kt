package com.bz.movies.apksize

import java.io.File
import java.util.zip.ZipFile
import org.gradle.api.DefaultTask
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

@DisableCachingByDefault(because = "The report is cheap to regenerate")
abstract class ApkSizeReportTask : DefaultTask() {

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mappingFile: RegularFileProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.ABSOLUTE)
    abstract val artifactFiles: ConfigurableFileCollection

    @get:Input
    abstract val classesArtifacts: ListProperty<String>

    @get:Input
    abstract val javaResArtifacts: ListProperty<String>

    @get:Input
    abstract val jniArtifacts: ListProperty<String>

    @get:Input
    abstract val assetsArtifacts: ListProperty<String>

    @get:Input
    abstract val keepRulesArtifacts: ListProperty<String>

    @get:Input
    abstract val rootComponent: Property<ResolvedComponentResult>

    @get:OutputFile
    abstract val reportFile: RegularFileProperty

    @TaskAction
    fun report() {
        val keptClasses = readKeptClasses(mappingFile.get().asFile)
        val graph = DependencyGraph.from(rootComponent.get())
        val stats = linkedMapOf<String, DependencyStats>()
        fun statsFor(key: String) = stats.getOrPut(key) { DependencyStats(key) }

        artifacts(classesArtifacts).forEach { (key, file) ->
            classEntries(file).forEach { (className, size) ->
                val dependency = statsFor(key)
                dependency.totalClasses++
                if (className in keptClasses) {
                    dependency.keptClasses++
                    dependency.keptClassBytes += size
                }
            }
        }
        artifacts(javaResArtifacts).forEach { (key, file) ->
            statsFor(key).javaResBytes += nonClassBytes(file)
        }
        artifacts(jniArtifacts).forEach { (key, file) ->
            statsFor(key).nativeBytes += fileBytes(file) { it.extension == "so" }
        }
        artifacts(assetsArtifacts).forEach { (key, file) ->
            statsFor(key).assetBytes += fileBytes(file) { true }
        }
        artifacts(keepRulesArtifacts).forEach { (key, file) ->
            val rules = keepRules(file)
            statsFor(key).keepRules += rules.size
            statsFor(key).broadKeepRules += rules.count { BROAD_KEEP.containsMatchIn(it) }
        }

        val rows = stats.values
            .filter { it.key != graph.root }
            .sortedByDescending { it.apkBytes }
        val report = ApkSizeReport(rows, graph).render()
        reportFile.get().asFile.apply {
            parentFile.mkdirs()
            writeText(report)
        }
        logger.lifecycle(ApkSizeReport(rows, graph).summary(reportFile.get().asFile))
    }

    private fun artifacts(entries: ListProperty<String>): List<Pair<String, File>> =
        entries.get().map { entry ->
            val (key, path) = entry.split(ARTIFACT_SEPARATOR, limit = 2)
            key to File(path)
        }

    private companion object {
        val BROAD_KEEP = Regex("""^-keep\S*\s.*\*\*""")
    }
}

internal const val ARTIFACT_SEPARATOR = "\t"

internal class DependencyStats(val key: String) {
    var totalClasses = 0
    var keptClasses = 0
    var keptClassBytes = 0L
    var javaResBytes = 0L
    var nativeBytes = 0L
    var assetBytes = 0L
    var keepRules = 0
    var broadKeepRules = 0

    val apkBytes: Long
        get() = keptClassBytes + javaResBytes + nativeBytes + assetBytes
}

internal class DependencyGraph(
    val root: String,
    val projects: Set<String>,
    val declared: Set<String>,
    val pulledInBy: Map<String, Set<String>>
) {
    fun origin(key: String): String = when {
        key in projects -> "project"
        key in declared -> "declared"
        else -> "transitive via " + pulledInBy[key].orEmpty().sorted().joinToString()
    }

    companion object {
        fun from(root: ResolvedComponentResult): DependencyGraph {
            val children = mutableMapOf<String, Set<String>>()
            val projects = mutableSetOf<String>()
            val queue = ArrayDeque(listOf(root))
            while (queue.isNotEmpty()) {
                val component = queue.removeFirst()
                val key = component.id.dependencyKey()
                if (key in children) continue
                if (component.id.isProject()) projects += key
                val selected = component.dependencies
                    .filterIsInstance<ResolvedDependencyResult>()
                    .map { it.selected }
                children[key] = selected.map { it.id.dependencyKey() }.toSet()
                queue += selected
            }
            val declared = projects.flatMap { children[it].orEmpty() }.toSet() - projects
            val pulledInBy = mutableMapOf<String, MutableSet<String>>()
            declared.forEach { start ->
                val seen = mutableSetOf(start)
                val pending = ArrayDeque(listOf(start))
                while (pending.isNotEmpty()) {
                    children[pending.removeFirst()].orEmpty()
                        .filter { it !in projects && seen.add(it) }
                        .forEach {
                            pulledInBy.getOrPut(it) { mutableSetOf() } += start
                            pending += it
                        }
                }
            }
            return DependencyGraph(root.id.dependencyKey(), projects, declared, pulledInBy)
        }
    }
}

private fun readKeptClasses(mapping: File): Set<String> {
    val kept = HashSet<String>()
    mapping.forEachLine { line ->
        if (line.isNotEmpty() && !line[0].isWhitespace() && line[0] != '#') {
            val arrow = line.indexOf(" -> ")
            if (arrow > 0) kept += line.substring(0, arrow)
        }
    }
    return kept
}

private fun classEntries(file: File): Sequence<Pair<String, Long>> = when {
    file.isDirectory -> file.walkTopDown()
        .filter { it.isFile && it.extension == "class" }
        .map { it.relativeTo(file).invariantSeparatorsPath.toClassName() to it.length() }
    file.isFile && file.extension == "jar" -> zipEntries(file)
        .filter { (name, _) -> name.endsWith(".class") && !name.startsWith("META-INF/") }
        .map { (name, size) -> name.toClassName() to size }
    else -> emptySequence()
}

private fun nonClassBytes(file: File): Long = when {
    file.isDirectory -> fileBytes(file) { it.extension != "class" }
    file.isFile && file.extension == "jar" -> zipEntries(file)
        .filter { (name, _) -> !name.endsWith(".class") }
        .sumOf { (_, size) -> size }
    else -> 0L
}

private fun zipEntries(file: File): Sequence<Pair<String, Long>> = ZipFile(file).use { zip ->
    zip.entries().asSequence()
        .filter { !it.isDirectory }
        .map { it.name to it.size.coerceAtLeast(0L) }
        .toList()
        .asSequence()
}

private fun fileBytes(file: File, include: (File) -> Boolean): Long = when {
    file.isDirectory -> file.walkTopDown().filter { it.isFile && include(it) }.sumOf { it.length() }
    file.isFile && include(file) -> file.length()
    else -> 0L
}

private fun keepRules(file: File): List<String> {
    val files = when {
        file.isDirectory -> file.walkTopDown().filter { it.isFile }.toList()
        file.isFile -> listOf(file)
        else -> emptyList()
    }
    return files.flatMap { it.readLines() }
        .map { it.trim() }
        .filter { it.startsWith("-keep") }
}

private fun String.toClassName(): String = removeSuffix(".class").replace('/', '.')
