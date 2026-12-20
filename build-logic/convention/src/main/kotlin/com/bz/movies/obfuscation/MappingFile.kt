package com.bz.movies.obfuscation

/**
 * A minimal model of an R8/ProGuard mapping file, detailed enough to compose two of them.
 *
 * See https://r8.googlesource.com/r8/+/refs/heads/main/doc/retrace.md for the format.
 */
internal class MappingFile(val header: List<String>, val classes: List<ClassMapping>) {
    fun write(out: Appendable) {
        header.forEach { out.append(it).append('\n') }
        classes.forEach { it.write(out) }
    }

    companion object {
        private val CLASS_LINE = Regex("""^(\S+) -> (\S+):$""")
        private val METHOD_LINE =
            Regex("""^(?:(\d+):(\d+):)?(\S+) (\S+)\(([^)]*)\)(?::(\d+)(?::(\d+))?)? -> (\S+)$""")
        private val FIELD_LINE = Regex("""^(\S+) (\S+) -> (\S+)$""")

        fun parse(text: String): MappingFile {
            val header = mutableListOf<String>()
            val classes = mutableListOf<ClassMapping>()
            var current: ClassMapping? = null
            text.lineSequence().forEach { raw ->
                val line = raw.trimEnd()
                if (line.isEmpty()) return@forEach
                val indented = line[0] == ' ' || line[0] == '\t'
                val trimmed = line.trim()
                val cls = current
                when {
                    !indented && trimmed.startsWith("#") -> {
                        if (cls == null) header += line else cls.metadata += trimmed
                    }

                    !indented -> {
                        val match = CLASS_LINE.matchEntire(trimmed)
                            ?: error("Unrecognized mapping line: $line")
                        current = ClassMapping(match.groupValues[1], match.groupValues[2])
                            .also { classes += it }
                    }

                    cls == null -> error("Member line before any class: $line")

                    trimmed.startsWith("#") -> {
                        val last = cls.members.lastOrNull()
                        if (last == null) cls.metadata += trimmed else last.comments += trimmed
                    }

                    else -> cls.members += parseMember(trimmed)
                }
            }
            return MappingFile(header, classes)
        }

        private fun parseMember(line: String): Member {
            METHOD_LINE.matchEntire(line)?.let { m ->
                val g = m.groupValues
                val qualifiedName = g[4]
                val dot = qualifiedName.lastIndexOf('.')
                val minStart = g[1].toIntOrNull()
                val minEnd = g[2].toIntOrNull()
                var origStart = g[6].toIntOrNull()
                var origEnd = g[7].toIntOrNull()
                if (minStart != null && origStart == null) {
                    // No original range means the original lines equal the minified ones.
                    origStart = minStart
                    origEnd = minEnd
                }
                return Method(
                    minStart = minStart,
                    minEnd = minEnd,
                    returnType = g[3],
                    holder = if (dot < 0) null else qualifiedName.substring(0, dot),
                    name = if (dot < 0) qualifiedName else qualifiedName.substring(dot + 1),
                    args = g[5],
                    origStart = origStart,
                    origEnd = origEnd,
                    obfuscated = g[8]
                )
            }
            FIELD_LINE.matchEntire(line)?.let { m ->
                val g = m.groupValues
                return Field(type = g[1], name = g[2], obfuscated = g[3])
            }
            error("Unrecognized member line: $line")
        }
    }
}

internal class ClassMapping(
    val original: String,
    val obfuscated: String,
    val metadata: MutableList<String> = mutableListOf(),
    val members: MutableList<Member> = mutableListOf()
) {
    val fields: List<Field> get() = members.filterIsInstance<Field>()

    /** Consecutive method lines that share a minified range form one inlining group. */
    val methodGroups: List<List<Method>> by lazy {
        val groups = mutableListOf<MutableList<Method>>()
        members.filterIsInstance<Method>().forEach { method ->
            val last = groups.lastOrNull()?.last()
            if (last != null && method.minStart != null && last.sameRange(method)) {
                groups.last() += method
            } else {
                groups += mutableListOf(method)
            }
        }
        groups
    }

    fun write(out: Appendable) {
        out.append(original).append(" -> ").append(obfuscated).append(":\n")
        metadata.forEach { out.append(it).append('\n') }
        members.forEach { it.write(out) }
    }
}

internal sealed class Member {
    abstract val obfuscated: String
    val comments: MutableList<String> = mutableListOf()

    abstract fun write(out: Appendable)

    protected fun writeComments(out: Appendable) {
        comments.forEach { out.append("      ").append(it).append('\n') }
    }
}

internal class Field(val type: String, val name: String, override val obfuscated: String) :
    Member() {
    override fun write(out: Appendable) {
        out.append("    ").append(type).append(' ').append(name)
            .append(" -> ").append(obfuscated).append('\n')
        writeComments(out)
    }
}

internal class Method(
    val minStart: Int?,
    val minEnd: Int?,
    val returnType: String,
    /** Set when the frame was inlined from another class. */
    val holder: String?,
    val name: String,
    /** Comma separated argument types, exactly as written in the mapping. */
    val args: String,
    val origStart: Int?,
    val origEnd: Int?,
    override val obfuscated: String
) : Member() {
    fun sameRange(other: Method) =
        minStart == other.minStart && minEnd == other.minEnd && obfuscated == other.obfuscated

    fun coversMinified(line: Int) = minStart != null && minEnd != null && line in minStart..minEnd

    /** Original line for a minified [line] that this entry covers. */
    fun originalLineFor(line: Int): Int? {
        val start = origStart ?: return null
        val end = origEnd ?: return start
        if (minStart == null || end == start) return start
        return start + (line - minStart)
    }

    override fun write(out: Appendable) {
        out.append("    ")
        if (minStart != null) out.append("$minStart:$minEnd:")
        out.append(returnType).append(' ')
        if (holder != null) out.append(holder).append('.')
        out.append(name).append('(').append(args).append(')')
        if (origStart != null) {
            out.append(':').append(origStart.toString())
            if (origEnd != null) out.append(':').append(origEnd.toString())
        }
        out.append(" -> ").append(obfuscated).append('\n')
        writeComments(out)
    }
}
