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
    private val dataWithoutCode =
        rows.filter { it.keptClasses == 0 && it.nativeBytes + it.assetBytes > 0 }
    private val keptByOwnRules = rows.filter { it.broadKeepRules > 0 && it.keptClasses > 0 }

    fun render(): String = buildString {
        appendLine("# Release APK size by dependency")
        appendLine()
        appendLine(
            "Sizes are uncompressed bytes before dexing and APK compression: " +
                "classes that survived R8, Java resources, native libraries (all ABIs) " +
                "and assets. Use them to rank dependencies, not as exact APK sizes."
        )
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
        section(
            "Native libraries or assets without surviving code",
            "R8 removed every class of these dependencies, but their native libraries " +
                "or assets are still packaged. They are the strongest removal candidates.",
            dataWithoutCode
        )
        section(
            "Kept by their own broad keep rules",
            "These dependencies ship consumer keep rules with package wildcards (`**`), " +
                "which keep classes alive whether your code uses them or not.",
            keptByOwnRules
        )
        val removed = rows.filter { it.apkBytes == 0L && it.totalClasses > 0 }
        if (removed.isNotEmpty()) {
            appendLine()
            appendLine("## Fully removed by R8")
            appendLine()
            appendLine(
                "These add nothing to the APK. Drop them only to speed up builds: " +
                    removed.joinToString { it.key }
            )
        }
    }

    fun summary(report: File): String = buildString {
        appendLine("Top dependencies by estimated release APK contribution:")
        shipped.take(SUMMARY_SIZE).forEach { row ->
            appendLine("  ${row.apkBytes.kb().padStart(10)}  ${row.key} (${graph.origin(row.key)})")
        }
        if (dataWithoutCode.isNotEmpty()) {
            appendLine("Native libraries or assets shipped without surviving code:")
            dataWithoutCode.forEach { appendLine("  ${it.key}") }
        }
        append("Full report: ${report.absolutePath}")
    }

    private fun StringBuilder.section(
        title: String,
        description: String,
        items: List<DependencyStats>
    ) {
        if (items.isEmpty()) return
        appendLine()
        appendLine("## $title")
        appendLine()
        appendLine(description)
        appendLine()
        items.forEach { appendLine("- ${it.key} (${graph.origin(it.key)}): ${it.apkBytes.kb()}") }
    }

    private companion object {
        const val SUMMARY_SIZE = 10
        const val BYTES_IN_KB = 1024.0
    }

    private fun Long.kb(): String = String.format(Locale.ROOT, "%.1f KB", this / BYTES_IN_KB)
}
