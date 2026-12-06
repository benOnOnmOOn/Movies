package com.bz.movies.apksize

internal class ApkSizeHtmlReport(
    private val rows: List<DependencyStats>,
    private val graph: DependencyGraph
) {
    fun render(): String = buildString {
        appendLine("<!doctype html>")
        appendLine("""<html lang="en"><head><meta charset="utf-8">""")
        appendLine("<title>Release APK size by dependency</title>")
        appendLine("<style>$STYLE</style></head><body>")
        appendLine("<h1>Release APK size by dependency</h1>")
        appendLine("<p>${SIZES_NOTE.escapeHtml()} Click a column header to sort.</p>")
        appendLine("<table><thead><tr>")
        COLUMNS.forEach { appendLine("<th>$it</th>") }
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
            append(textCell(row.notes.joinToString()))
            appendLine("</tr>")
        }
        appendLine("</tbody></table>")
        appendLine("<script>$SORT_SCRIPT</script>")
        appendLine("</body></html>")
    }

    private fun textCell(value: String) = "<td>${value.escapeHtml()}</td>"

    private fun numberCell(value: Long) = """<td class="number" data-value="$value">$value</td>"""

    private fun bytesCell(value: Long) =
        """<td class="number" data-value="$value">${value.kb()}</td>"""

    private fun String.escapeHtml() = replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private companion object {
        val COLUMNS = listOf(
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

        const val STYLE = """
body { font-family: sans-serif; margin: 16px; }
table { border-collapse: collapse; width: 100%; }
th, td { border: 1px solid #ccc; padding: 4px 8px; }
th { cursor: pointer; background: #f0f0f0; position: sticky; top: 0; }
th[data-order="asc"]::after { content: " \25B2"; }
th[data-order="desc"]::after { content: " \25BC"; }
td.number { text-align: right; }
tbody tr:nth-child(even) { background: #fafafa; }
"""

        const val SORT_SCRIPT = """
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
