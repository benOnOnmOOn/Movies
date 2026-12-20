package com.bz.movies.obfuscation

/**
 * Composes an application mapping with the mappings embedded in pre-obfuscated libraries.
 *
 * The app's R8 run sees a library's already obfuscated names, so its mapping translates
 * `final name -> library obfuscated name`. Each library mapping translates
 * `library obfuscated name -> original name`. The composed mapping goes straight from the
 * final names in the APK to the original source names, so one mapping file retraces everything.
 */
internal class MappingComposer(libraries: List<MappingFile>) {
    private val libraryClasses: Map<String, ClassMapping>
    private val libraryOriginalNames: Map<String, String>

    init {
        val byObfuscated = linkedMapOf<String, ClassMapping>()
        // Classes R8 removed or merged away get a placeholder name that every library reuses;
        // they do not exist at runtime, so nothing in the app can refer to them.
        libraries.flatMap {
            it.classes
        }.filterNot { it.obfuscated.startsWith(REMOVED_CLASS_PREFIX) }.forEach { cls ->
            val previous = byObfuscated.putIfAbsent(cls.obfuscated, cls)
            check(previous == null || previous.original == cls.original) {
                "Obfuscated class ${cls.obfuscated} maps to both ${previous!!.original} and " +
                    "${cls.original}. Keep package names in obfuscated libraries."
            }
        }
        libraryClasses = byObfuscated
        libraryOriginalNames = byObfuscated.mapValues { it.value.original }
    }

    fun compose(app: MappingFile): MappingFile {
        val composed = app.classes.map(::composeClass).toMutableList()

        // Library classes the app's R8 left completely untouched do not appear in the app
        // mapping, yet their names in the APK are still the library's obfuscated ones.
        val mentioned = app.classes.flatMap { listOf(it.original, it.obfuscated) }.toSet()
        libraryClasses.values
            .filter { it.obfuscated !in mentioned && it.isRenamedOrRemapped() }
            .forEach { composed += it }

        return MappingFile(app.header, composed)
    }

    private fun ClassMapping.isRenamedOrRemapped() = original != obfuscated || members.isNotEmpty()

    private fun composeClass(appClass: ClassMapping): ClassMapping {
        val library = libraryClasses[appClass.original]
        val result = ClassMapping(
            original = library?.original ?: appClass.original,
            obfuscated = appClass.obfuscated
        )
        if (library != null) {
            // The library knows the real source file; the app only saw "SourceFile".
            result.metadata += library.metadata
            result.metadata += appClass.metadata.filterNot { it.isSourceFileMetadata() }
        } else {
            result.metadata += appClass.metadata
        }

        appClass.members.filterIsInstance<Field>().forEach { field ->
            val libraryField = library?.fields
                ?.filter { it.obfuscated == field.name }
                ?.let { candidates ->
                    candidates.singleOrNull()
                        ?: candidates.firstOrNull { it.type == originalType(field.type) }
                }
            result.members += Field(
                type = originalType(field.type),
                name = libraryField?.name ?: field.name,
                obfuscated = field.obfuscated
            ).also { it.comments += field.comments }
        }

        appClass.methodGroups.forEach { group ->
            result.members += composeGroup(appClass.original, result.original, group)
        }
        return result
    }

    /** A single frame of a composed inlining group. */
    private data class Frame(
        val returnType: String,
        /** Original class name of the frame, always set. */
        val holder: String,
        val name: String,
        val args: String,
        val line: Int?,
        val comments: List<String>
    )

    private fun composeGroup(
        appHolder: String,
        outputHolder: String,
        group: List<Method>
    ): List<Method> {
        val first = group.first()
        val minStart = first.minStart
        val minEnd = first.minEnd
        if (minStart == null || minEnd == null || minEnd - minStart > MAX_EXPANDED_RANGE) {
            val frames = group.flatMap { expandFrame(appHolder, it, it.origStart) }
            return emit(
                outputHolder,
                first.obfuscated,
                minStart,
                minEnd,
                frames,
                frames,
                linear = false
            )
        }

        // Only the innermost frame maps a range; outer frames are single call sites.
        val outerFrames = group.drop(1).flatMap { expandFrame(appHolder, it, it.origStart) }
        val perLine = (minStart..minEnd).map { line ->
            expandFrame(appHolder, first, first.originalLineFor(line)) + outerFrames
        }

        val result = mutableListOf<Method>()
        var runStart = 0
        while (runStart < perLine.size) {
            var runEnd = runStart
            var linear: Boolean? = null
            while (runEnd + 1 < perLine.size) {
                val step = continuation(perLine[runEnd], perLine[runEnd + 1]) ?: break
                if (linear != null && linear != step) break
                linear = step
                runEnd++
            }
            result += emit(
                outputHolder,
                first.obfuscated,
                minStart + runStart,
                minStart + runEnd,
                perLine[runStart],
                perLine[runEnd],
                linear = linear == true
            )
            runStart = runEnd + 1
        }
        return result
    }

    /**
     * Whether [next] continues [current]: `false` when identical (constant line), `true` when only
     * the innermost line advanced by one, `null` when a new range has to start.
     */
    private fun continuation(current: List<Frame>, next: List<Frame>): Boolean? {
        if (current.size != next.size) return null
        if (current.drop(1) != next.drop(1)) return null
        val a = current.first()
        val b = next.first()
        if (a.copy(line = b.line) != b) return null
        return when {
            a.line == b.line -> false
            a.line != null && b.line != null && b.line == a.line + 1 -> true
            else -> null
        }
    }

    private fun emit(
        outputHolder: String,
        obfuscated: String,
        minStart: Int?,
        minEnd: Int?,
        startFrames: List<Frame>,
        endFrames: List<Frame>,
        linear: Boolean
    ): List<Method> = startFrames.mapIndexed { index, frame ->
        val endLine = if (index == 0 && linear) endFrames.first().line else frame.line
        Method(
            minStart = minStart,
            minEnd = minEnd,
            returnType = frame.returnType,
            holder = frame.holder.takeIf { it != outputHolder },
            name = frame.name,
            args = frame.args,
            // An entry with a minified range but no original line would read as "same as minified".
            origStart = frame.line ?: if (minStart != null) 0 else null,
            // Like R8: the innermost frame carries a range, the caller frames a single line.
            origEnd = if (index == 0) endLine ?: if (minStart != null) 0 else null else null,
            obfuscated = obfuscated
        ).also { it.comments += frame.comments }
    }

    /**
     * Turns one frame of the app mapping, expressed in library obfuscated names, into the
     * original frames it stands for. Inlining inside the library makes one frame many.
     */
    private fun expandFrame(appHolder: String, frame: Method, libraryLine: Int?): List<Frame> {
        val holder = frame.holder ?: appHolder
        val library = libraryClasses[holder]
        val passThrough = Frame(
            returnType = originalType(frame.returnType),
            holder = libraryOriginalNames[holder] ?: holder,
            name = frame.name,
            args = originalArgs(frame.args),
            line = libraryLine,
            comments = frame.comments
        )
        if (library == null) return listOf(passThrough)

        val candidates = library.methodGroups.filter { it.first().obfuscated == frame.name }
        if (candidates.isEmpty()) return listOf(passThrough)

        if (libraryLine != null) {
            val byLine = candidates.filter { it.first().coversMinified(libraryLine) }
            val match = byLine.singleOrNull() ?: byLine.firstOrNull { it.matchesSignature(frame) }
            if (match != null) {
                return match.mapIndexed { index, libraryFrame ->
                    Frame(
                        returnType = libraryFrame.returnType,
                        holder = libraryFrame.holder ?: library.original,
                        name = libraryFrame.name,
                        args = libraryFrame.args,
                        line = if (index == 0) {
                            libraryFrame.originalLineFor(libraryLine)
                        } else {
                            libraryFrame.origStart
                        },
                        comments = libraryFrame.comments.filterNot { it.isResidualSignature() } +
                            if (index == match.lastIndex) frame.comments else emptyList()
                    )
                }
            }
        }

        // No line information to go by: resolve the residual method by name and signature.
        val residual = candidates.map { it.last() }
            .filter { it.holder == null }
            .let { methods ->
                methods.singleOrNull()
                    ?: methods.firstOrNull { it.matchesSignature(frame) }
            }
            ?: return listOf(passThrough)
        return listOf(
            Frame(
                returnType = residual.returnType,
                holder = library.original,
                name = residual.name,
                args = residual.args,
                line = libraryLine,
                comments = frame.comments
            )
        )
    }

    private fun List<Method>.matchesSignature(frame: Method) = last().matchesSignature(frame)

    private fun Method.matchesSignature(frame: Method) =
        args == originalArgs(frame.args) && returnType == originalType(frame.returnType)

    private fun originalArgs(args: String) =
        if (args.isEmpty()) args else args.split(',').joinToString(",") { originalType(it) }

    private fun originalType(type: String): String {
        val base = type.substringBefore('[')
        val original = libraryOriginalNames[base] ?: return type
        return original + type.substring(base.length)
    }

    private fun String.isSourceFileMetadata() = contains("\"id\":\"sourceFile\"")

    private fun String.isResidualSignature() = contains("com.android.tools.r8.residualsignature")

    private companion object {
        /** Ranges wider than this are not split per line (R8 uses huge ranges for PC mappings). */
        const val MAX_EXPANDED_RANGE = 20_000

        const val REMOVED_CLASS_PREFIX = "R8\$\$REMOVED\$\$CLASS\$\$"
    }
}
