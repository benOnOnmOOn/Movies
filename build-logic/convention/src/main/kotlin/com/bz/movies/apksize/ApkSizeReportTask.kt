package com.bz.movies.apksize

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipFile
import org.gradle.api.DefaultTask
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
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

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val apkDirectory: DirectoryProperty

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

    @get:OutputFile
    abstract val htmlReportFile: RegularFileProperty

    @TaskAction
    fun report() {
        val obfuscatedToOriginal = readMapping(mappingFile.get().asFile)
        val keptClasses = obfuscatedToOriginal.values.toSet()
        val keptMethods = dexMethodCounts(apkDirectory.get().asFile, obfuscatedToOriginal)
        val unclaimedApkEntries = apkEntrySizes(apkDirectory.get().asFile).toMutableMap()
        fun claim(apkPath: String): Long = unclaimedApkEntries.remove(apkPath) ?: 0L
        val graph = DependencyGraph.from(rootComponent.get())
        val stats = linkedMapOf<String, DependencyStats>()
        fun statsFor(key: String) =
            stats.getOrPut(key) { DependencyStats(key, isProject = key in graph.projects) }

        artifacts(classesArtifacts).forEach { (key, file) ->
            classEntries(file).forEach { entry ->
                val dependency = statsFor(key)
                dependency.totalClasses++
                if (entry.isAnnotation) dependency.annotationClasses++
                if (entry.name in keptClasses) {
                    dependency.keptClasses++
                    dependency.keptClassBytes += entry.size
                    dependency.keptMethods += keptMethods[entry.name] ?: 0
                }
            }
        }
        artifacts(javaResArtifacts).forEach { (key, file) ->
            statsFor(key).javaResBytes += relativePaths(file)
                .filter { !it.endsWith(".class") }
                .sumOf { claim(it) }
        }
        artifacts(jniArtifacts).forEach { (key, file) ->
            statsFor(key).nativeBytes += relativePaths(file)
                .filter { it.endsWith(".so") }
                .sumOf { claim("lib/" + it.split('/').takeLast(2).joinToString("/")) }
        }
        artifacts(assetsArtifacts).forEach { (key, file) ->
            statsFor(key).assetBytes += relativePaths(file).sumOf { claim("assets/$it") }
        }
        artifacts(keepRulesArtifacts).forEach { (key, file) ->
            val rules = keepRules(file)
            statsFor(key).keepRules += rules.size
            statsFor(key).broadKeepRules += rules.count { BROAD_KEEP.containsMatchIn(it) }
        }

        val rows = stats.values
            .filter { it.key != graph.root }
            .sortedByDescending { it.apkBytes }
        val report = ApkSizeReport(rows, graph)
        val markdown = reportFile.get().asFile
        val html = htmlReportFile.get().asFile
        markdown.parentFile.mkdirs()
        markdown.writeText(report.render())
        html.parentFile.mkdirs()
        html.writeText(ApkSizeHtmlReport(rows, graph).render())
        logger.lifecycle(report.summary(markdown, html))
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

internal class DependencyStats(val key: String, val isProject: Boolean) {
    var totalClasses = 0
    var annotationClasses = 0
    var keptClasses = 0
    var keptMethods = 0
    var keptClassBytes = 0L
    var javaResBytes = 0L
    var nativeBytes = 0L
    var assetBytes = 0L
    var keepRules = 0
    var broadKeepRules = 0

    val apkBytes: Long
        get() = keptClassBytes + javaResBytes + nativeBytes + assetBytes

    val isRemoved: Boolean
        get() = apkBytes == 0L && totalClasses > 0

    val isDataWithoutCode: Boolean
        get() = keptClasses == 0 && nativeBytes + assetBytes > 0

    val isKeptByOwnRules: Boolean
        get() = broadKeepRules > 0 && keptClasses > 0

    val isCompileOnlyCandidate: Boolean
        get() = isRemoved && annotationClasses > 0 && !isProject

    val notes: List<String>
        get() = buildList {
            if (isDataWithoutCode) add("native libs or assets without code")
            if (isKeptByOwnRules) add("kept by own broad keep rules")
            if (isCompileOnlyCandidate) add("compile-only candidate")
            if (isRemoved && !isCompileOnlyCandidate) add("removed by R8")
        }
}

internal class DependencyGraph(
    val root: String,
    val projects: Set<String>,
    val declared: Set<String>
) {
    fun origin(key: String): String = when (key) {
        in projects -> "project"
        in declared -> "declared"
        else -> "transitive"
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
            return DependencyGraph(root.id.dependencyKey(), projects, declared)
        }
    }
}

private fun readMapping(mapping: File): Map<String, String> {
    val obfuscatedToOriginal = HashMap<String, String>()
    mapping.forEachLine { line ->
        if (line.isNotEmpty() && !line[0].isWhitespace() && line[0] != '#') {
            val arrow = line.indexOf(" -> ")
            if (arrow > 0) {
                val obfuscated = line.substring(arrow + MAPPING_ARROW.length).removeSuffix(":")
                obfuscatedToOriginal[obfuscated] = line.substring(0, arrow)
            }
        }
    }
    return obfuscatedToOriginal
}

private const val MAPPING_ARROW = " -> "

private val DEX_ENTRY = Regex("""classes\d*\.dex""")

private fun dexMethodCounts(
    apkDirectory: File,
    obfuscatedToOriginal: Map<String, String>
): Map<String, Int> = buildMap {
    apkDirectory.walkTopDown().filter { it.isFile && it.extension == "apk" }.forEach { apk ->
        ZipFile(apk).use { zip ->
            zip.entries().asSequence().filter { DEX_ENTRY.matches(it.name) }.forEach { entry ->
                val bytes = zip.getInputStream(entry).use { it.readBytes() }
                DexFile(bytes).classMethodCounts().forEach { (name, methods) ->
                    put(obfuscatedToOriginal[name] ?: name, methods)
                }
            }
        }
    }
}

private class DexFile(private val bytes: ByteArray) {
    private val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

    fun classMethodCounts(): List<Pair<String, Int>> {
        val classDefsSize = buffer.getInt(CLASS_DEFS_SIZE)
        val classDefsOff = buffer.getInt(CLASS_DEFS_OFF)
        return List(classDefsSize) { index ->
            val classDef = classDefsOff + index * CLASS_DEF_SIZE
            val typeIdx = buffer.getInt(classDef)
            className(typeIdx) to methodCount(buffer.getInt(classDef + CLASS_DATA_OFF))
        }
    }

    private fun className(typeIdx: Int): String {
        val stringIdx = buffer.getInt(buffer.getInt(TYPE_IDS_OFF) + typeIdx * Int.SIZE_BYTES)
        val stringIdOff = buffer.getInt(STRING_IDS_OFF) + stringIdx * Int.SIZE_BYTES
        val stringDataOff = buffer.getInt(stringIdOff)
        var position = readUleb128(stringDataOff).second
        val start = position
        while (bytes[position] != 0.toByte()) position++
        return String(bytes, start, position - start, Charsets.UTF_8)
            .removePrefix("L")
            .removeSuffix(";")
            .replace('/', '.')
    }

    private fun methodCount(classDataOff: Int): Int {
        if (classDataOff == 0) return 0
        var position = classDataOff
        val sizes = IntArray(CLASS_DATA_SIZES) {
            val (value, next) = readUleb128(position)
            position = next
            value
        }
        return sizes[DIRECT_METHODS] + sizes[VIRTUAL_METHODS]
    }

    private fun readUleb128(start: Int): Pair<Int, Int> {
        var result = 0
        var shift = 0
        var position = start
        while (true) {
            val byte = bytes[position++].toInt() and BYTE_MASK
            result = result or ((byte and ULEB_VALUE_MASK) shl shift)
            if (byte and ULEB_CONTINUATION == 0) return result to position
            shift += ULEB_SHIFT
        }
    }

    private companion object {
        const val STRING_IDS_OFF = 0x3C
        const val TYPE_IDS_OFF = 0x44
        const val CLASS_DEFS_SIZE = 0x60
        const val CLASS_DEFS_OFF = 0x64
        const val CLASS_DEF_SIZE = 0x20
        const val CLASS_DATA_OFF = 0x18
        const val CLASS_DATA_SIZES = 4
        const val DIRECT_METHODS = 2
        const val VIRTUAL_METHODS = 3
        const val BYTE_MASK = 0xFF
        const val ULEB_VALUE_MASK = 0x7F
        const val ULEB_CONTINUATION = 0x80
        const val ULEB_SHIFT = 7
    }
}

internal class ClassEntry(val name: String, val size: Long, val isAnnotation: Boolean)

private fun classEntries(file: File): List<ClassEntry> = when {
    file.isDirectory -> file.walkTopDown()
        .filter { it.isFile && it.extension == "class" }
        .map {
            val name = it.relativeTo(file).invariantSeparatorsPath.toClassName()
            ClassEntry(name, it.length(), isAnnotationClass(it.readBytes()))
        }
        .toList()

    file.isFile && file.extension == "jar" -> ZipFile(file).use { zip ->
        zip.entries().asSequence()
            .filter { !it.isDirectory && it.name.endsWith(".class") }
            .filter { !it.name.startsWith("META-INF/") }
            .map { entry ->
                val bytes = zip.getInputStream(entry).use { it.readBytes() }
                ClassEntry(
                    entry.name.toClassName(),
                    entry.size.coerceAtLeast(0L),
                    isAnnotationClass(bytes)
                )
            }
            .toList()
    }

    else -> emptyList()
}

private fun isAnnotationClass(bytes: ByteArray): Boolean = runCatching {
    val buffer = ByteBuffer.wrap(bytes)
    var position = ClassFile.CONSTANT_POOL_START
    var index = 1
    val count = buffer.getShort(ClassFile.CONSTANT_POOL_COUNT).toInt() and ClassFile.U2_MASK
    while (index < count) {
        val tag = bytes[position].toInt()
        position += 1 + ClassFile.constantSize(tag, buffer, position)
        index += if (tag == ClassFile.LONG || tag == ClassFile.DOUBLE) 2 else 1
    }
    (buffer.getShort(position).toInt() and ClassFile.ACC_ANNOTATION) != 0
}.getOrDefault(false)

private object ClassFile {
    const val CONSTANT_POOL_COUNT = 8
    const val CONSTANT_POOL_START = 10
    const val U2_MASK = 0xFFFF
    const val ACC_ANNOTATION = 0x2000
    const val LONG = 5
    const val DOUBLE = 6
    private const val UTF8 = 1
    private const val METHOD_HANDLE = 15
    private val TWO_BYTES = setOf(7, 8, 16, 19, 20)
    private val FOUR_BYTES = setOf(3, 4, 9, 10, 11, 12, 17, 18)
    private const val METHOD_HANDLE_SIZE = 3
    private const val U2_SIZE = 2
    private const val U4_SIZE = 4
    private const val WIDE_SIZE = 8

    fun constantSize(tag: Int, buffer: ByteBuffer, position: Int): Int = when (tag) {
        UTF8 -> U2_SIZE + (buffer.getShort(position + 1).toInt() and U2_MASK)
        in TWO_BYTES -> U2_SIZE
        in FOUR_BYTES -> U4_SIZE
        LONG, DOUBLE -> WIDE_SIZE
        METHOD_HANDLE -> METHOD_HANDLE_SIZE
        else -> error("Unknown constant pool tag $tag")
    }
}

private fun relativePaths(file: File): Sequence<String> = when {
    file.isDirectory -> file.walkTopDown()
        .filter { it.isFile }
        .map { it.relativeTo(file).invariantSeparatorsPath }

    file.isFile && file.extension == "jar" -> zipEntries(file).map { (name, _) -> name }

    else -> emptySequence()
}

private fun apkEntrySizes(apkDirectory: File): Map<String, Long> = buildMap {
    apkDirectory.walkTopDown().filter { it.isFile && it.extension == "apk" }.forEach { apk ->
        zipEntries(apk).forEach { (name, size) -> put(name, size) }
    }
}

private fun zipEntries(file: File): Sequence<Pair<String, Long>> = ZipFile(file).use { zip ->
    zip.entries().asSequence()
        .filter { !it.isDirectory }
        .map { it.name to it.size.coerceAtLeast(0L) }
        .toList()
        .asSequence()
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
