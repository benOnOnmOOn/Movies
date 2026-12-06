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
    private val dataWithoutCode = rows.filter { it.isDataWithoutCode() }
    private val keptByOwnRules = rows.filter { it.isKeptByOwnRules() }
    private val compileOnly = rows.filter { it.isCompileOnlyCandidate() }
    private val removed = rows.filter { it.isRemoved() && !it.isCompileOnlyCandidate() }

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

    fun renderHtml(): String = buildString {
        appendLine("<!doctype html>")
        appendLine("<html lang=\"en\"><head><meta charset=\"utf-8\">")
        appendLine("<title>Release APK size by dependency</title>")
        appendLine("<style>$HTML_STYLE</style></head><body>")
        appendLine("<h1>Release APK size by dependency</h1>")
        appendLine("<p>${SIZES_NOTE.escapeHtml()} Click a column header to sort.</p>")
        appendLine("<table><thead><tr>")
        HTML_COLUMNS.forEach { appendLine("<th>$it</th>") }
        appendLine("</tr></thead><tbody>")
        rows.filter { it.apkBytes > 0 || it.totalClasses > 0 }.forEach { row ->
            append("<tr>")
            append(textCell(row.key))
            append(textCell(graph.origin(row.key)))
            append(numberCell(row.keptClasses.toLong()))
            append(numberCell(row.totalClasses.toLong()))
            append(numberCell(row.keptMethods.toLong()))
            append(numberCell(row.annotationClasses.toLong()))
            append(bytesCell(row.keptClassBytes))
            append(bytesCell(row.javaResBytes))
            append(bytesCell(row.nativeBytes))
            append(bytesCell(row.assetBytes))
            append(numberCell(row.keepRules.toLong()))
            append(numberCell(row.broadKeepRules.toLong()))
            append(bytesCell(row.apkBytes))
            append(textCell(row.notes().joinToString()))
            appendLine("</tr>")
        }
        appendLine("</tbody></table>")
        appendLine("<script>$HTML_SORT_SCRIPT</script>")
        appendLine("</body></html>")
    }

    fun summary(markdown: File, html: File): String = buildString {
        appendLine("Top dependencies by estimated release APK contribution:")
        shipped.take(SUMMARY_SIZE).forEach { row ->
            appendLine("  ${row.apkBytes.kb().padStart(10)}  ${row.key} (${graph.origin(row.key)})")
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

    private fun DependencyStats.isProject() = graph.origin(key) == "project"

    private fun DependencyStats.isRemoved() = apkBytes == 0L && totalClasses > 0

    private fun DependencyStats.isDataWithoutCode() =
        keptClasses == 0 && nativeBytes + assetBytes > 0

    private fun DependencyStats.isKeptByOwnRules() = broadKeepRules > 0 && keptClasses > 0

    private fun DependencyStats.isCompileOnlyCandidate() =
        isRemoved() && annotationClasses > 0 && !isProject()

    private fun DependencyStats.notes(): List<String> = buildList {
        if (isDataWithoutCode()) add("native libs or assets without code")
        if (isKeptByOwnRules()) add("kept by own broad keep rules")
        if (isCompileOnlyCandidate()) add("compile-only candidate")
        if (isRemoved() && !isCompileOnlyCandidate()) add("removed by R8")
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

    private fun textCell(value: String) = "<td>${value.escapeHtml()}</td>"

    private fun numberCell(value: Long) = "<td class=\"number\" data-value=\"$value\">$value</td>"

    private fun bytesCell(value: Long) =
        "<td class=\"number\" data-value=\"$value\">${value.kb()}</td>"

    private fun String.escapeHtml() = replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun Long.kb(): String = String.format(Locale.ROOT, "%.1f KB", this / BYTES_IN_KB)

    private companion object {
        const val SUMMARY_SIZE = 10
        const val BYTES_IN_KB = 1024.0

        const val SIZES_NOTE =
            "Sizes are uncompressed bytes. Kept class bytes are class files that survived " +
                "R8, measured before dexing. Java resources, native libraries and assets " +
                "count only files that are packaged in the APK."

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

        val HTML_COLUMNS = listOf(
            "Dependency",
            "Origin",
            "Kept classes",
            "Total classes",
            "Kept methods",
            "Annotation classes",
            "Kept class bytes",
            "Java res",
            "Native",
            "Assets",
            "Keep rules",
            "Broad keep rules",
            "Total",
            "Notes"
        )

        const val HTML_STYLE = """
body { font-family: sans-serif; margin: 16px; }
table { border-collapse: collapse; width: 100%; }
th, td { border: 1px solid #ccc; padding: 4px 8px; }
th { cursor: pointer; background: #f0f0f0; position: sticky; top: 0; }
th[data-order="asc"]::after { content: " \25B2"; }
th[data-order="desc"]::after { content: " \25BC"; }
td.number { text-align: right; }
tbody tr:nth-child(even) { background: #fafafa; }
"""

        const val HTML_SORT_SCRIPT = """
document.querySelectorAll("th").forEach((header, column) => {
  header.addEventListener("click", () => {
    const body = header.closest("table").tBodies[0];
    const ascending = header.dataset.order !== "asc";
    header.parentElement.querySelectorAll("th").forEach((th) => delete th.dataset.order);
    header.dataset.order = ascending ? "asc" : "desc";
    const value = (row) => row.cells[column].dataset.value ?? row.cells[column].textContent;
    const rows = [...body.rows].sort((a, b) => {
      const x = value(a);
      const y = value(b);
      const numeric = x !== "" && y !== "" && !isNaN(x) && !isNaN(y);
      const result = numeric ? Number(x) - Number(y) : x.localeCompare(y);
      return ascending ? result : -result;
    });
    body.append(...rows);
  });
});
"""
    }
}
