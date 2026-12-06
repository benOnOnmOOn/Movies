package com.bz.movies.apksize

import java.io.File
import java.util.Locale
import org.gradle.api.artifacts.component.ComponentIdentifier
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.component.ProjectComponentIdentifier

internal fun ComponentIdentifier.dependencyKey(): String = when (this) {
    is ModuleComponentIdentifier -> "$group:$module"
    is ProjectComponentIdentifier -> projectPath
    else -> displayName
}

internal fun ComponentIdentifier.isProject(): Boolean = this is ProjectComponentIdentifier

internal class ApkSizeReport(
    private val rows: List<DependencyStats>,
    private val graph: DependencyGraph
) {
    private val shipped = rows.filter { it.apkBytes > 0 }
    private val dataWithoutCode = rows.filter { it.isDataWithoutCode }
    private val keptByOwnRules = rows.filter { it.isKeptByOwnRules }
    private val compileOnly = rows.filter { it.isCompileOnlyCandidate }
    private val removed = rows.filter { it.isRemoved && !it.isCompileOnlyCandidate }

    fun render(): String = buildString {
        appendLine("# Release APK size by dependency")
        appendLine()
        appendLine(SIZES_NOTE)
        appendLine()
        appendLine(
            "| Dependency | Origin | Kept classes | Kept methods | Kept class bytes | " +
                "Java res | Native | Assets | Keep rules (broad) | Total |"
        )
        appendLine("|:-|:-|-:|-:|-:|-:|-:|-:|-:|-:|")
        shipped.forEach { row ->
            appendLine(
                "| ${row.key} | ${graph.origin(row.key)} " +
                    "| ${row.keptClasses}/${row.totalClasses} | ${row.keptMethods} " +
                    "| ${row.keptClassBytes.kb()} | ${row.javaResBytes.kb()} " +
                    "| ${row.nativeBytes.kb()} | ${row.assetBytes.kb()} " +
                    "| ${row.keepRules} (${row.broadKeepRules}) | ${row.apkBytes.kb()} |"
            )
        }
        section(DATA_WITHOUT_CODE_TITLE, DATA_WITHOUT_CODE_TEXT, dataWithoutCode) {
            it.apkBytes.kb()
        }
        section(KEPT_BY_RULES_TITLE, KEPT_BY_RULES_TEXT, keptByOwnRules) { it.apkBytes.kb() }
        section(COMPILE_ONLY_TITLE, COMPILE_ONLY_TEXT, compileOnly) {
            "${it.annotationClasses} of ${it.totalClasses} classes are annotations"
        }
        if (removed.isNotEmpty()) {
            appendLine()
            appendLine("## $REMOVED_TITLE")
            appendLine()
            appendLine("$REMOVED_TEXT ${removed.joinToString { it.key }}")
        }
    }

    fun summary(markdown: File, html: File): String = buildString {
        appendLine("Top dependencies by estimated release APK contribution:")
        shipped.take(SUMMARY_SIZE).forEach { row ->
            appendLine(
                "  ${row.apkBytes.kb().padStart(SIZE_COLUMN)}  ${row.key} (${graph.origin(row.key)})"
            )
        }
        if (dataWithoutCode.isNotEmpty()) {
            appendLine("Native libraries or assets shipped without surviving code:")
            dataWithoutCode.forEach { appendLine("  ${it.key}") }
        }
        if (compileOnly.isNotEmpty()) {
            appendLine("Compile-only candidates:")
            compileOnly.forEach { appendLine("  ${it.key} (${graph.origin(it.key)})") }
        }
        appendLine("Report: ${markdown.absolutePath}")
        append("HTML report: ${html.absolutePath}")
    }

    private fun StringBuilder.section(
        title: String,
        description: String,
        items: List<DependencyStats>,
        detail: (DependencyStats) -> String
    ) {
        if (items.isEmpty()) return
        appendLine()
        appendLine("## $title")
        appendLine()
        appendLine(description)
        appendLine()
        items.forEach { appendLine("- ${it.key} (${graph.origin(it.key)}): ${detail(it)}") }
    }

    private companion object {
        const val SUMMARY_SIZE = 10
        const val SIZE_COLUMN = 10

        const val DATA_WITHOUT_CODE_TITLE = "Native libraries or assets without surviving code"
        const val DATA_WITHOUT_CODE_TEXT =
            "R8 removed every class of these dependencies, but their native libraries " +
                "or assets are still packaged. They are the strongest removal candidates."

        const val KEPT_BY_RULES_TITLE = "Kept by their own broad keep rules"
        const val KEPT_BY_RULES_TEXT =
            "These dependencies ship consumer keep rules with package wildcards (`**`), " +
                "which keep classes alive whether your code uses them or not."

        const val COMPILE_ONLY_TITLE = "Compile-only candidates"
        const val COMPILE_ONLY_TEXT =
            "R8 removed all of their code and none of their files ship, but they contain " +
                "annotation types your code may compile against. Declare them `compileOnly`, " +
                "and exclude them where they arrive transitively, instead of removing them."

        const val REMOVED_TITLE = "Fully removed by R8"
        const val REMOVED_TEXT =
            "These add nothing to the APK and contain no annotations. " +
                "Drop them only to speed up builds:"
    }
}

internal const val SIZES_NOTE =
    "Sizes are uncompressed bytes. Kept class bytes are class files that survived " +
        "R8, measured before dexing. Java resources, native libraries and assets " +
        "count only files that are packaged in the APK."

private const val BYTES_IN_KB = 1024.0

internal fun Long.kb(): String = String.format(Locale.ROOT, "%.1f KB", this / BYTES_IN_KB)
