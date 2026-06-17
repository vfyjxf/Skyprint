package dev.vfyjxf.skyprint.gradle

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

abstract class CheckFullyQualifiedNamesTask extends DefaultTask {

    private static final fullyQualifiedType =
            ~/\b(?:[a-z_$][A-Za-z0-9_$]*\.){2,}[A-Z][A-Za-z0-9_$]*(?:\.[A-Z][A-Za-z0-9_$]*)*/

    @InputFiles
    @PathSensitive(PathSensitivity.RELATIVE)
    abstract ConfigurableFileCollection getSourceFiles()

    @TaskAction
    void check() {
        def violations = []
        for (File source : sourceFiles.files.findAll { it.file }.sort { it.path }) {
            scanSource(source, violations)
        }

        if (!violations.isEmpty()) {
            throw new GradleException(
                    "Fully qualified Java type references are not allowed; add imports instead:\n"
                            + violations.join('\n'))
        }
    }

    void scanSource(File source, List<String> violations) {
        SourceState state = new SourceState()
        source.readLines('UTF-8').eachWithIndex { rawLine, index ->
            def lineNumber = index + 1
            def line = CheckFullyQualifiedNamesTask.sanitizeCodeLine(rawLine, state)
            def trimmed = line.trim()
            if (trimmed.startsWith('package ') || trimmed.startsWith('import ')) {
                return
            }

            def matcher = line =~ fullyQualifiedType
            matcher.each { match ->
                violations << "${project.relativePath(source)}:${lineNumber}: use an import for '${match}'"
            }
        }
    }

    private static String sanitizeCodeLine(String rawLine, SourceState state) {
        StringBuilder sanitized = new StringBuilder(rawLine.length())
        int index = 0
        while (index < rawLine.length()) {
            if (state.inBlockComment) {
                int end = rawLine.indexOf('*/', index)
                if (end < 0) {
                    appendSpaces(sanitized, rawLine.length() - index)
                    return sanitized.toString()
                }
                appendSpaces(sanitized, end + 2 - index)
                state.inBlockComment = false
                index = end + 2
                continue
            }

            if (state.inTextBlock) {
                int end = rawLine.indexOf('"""', index)
                if (end < 0) {
                    appendSpaces(sanitized, rawLine.length() - index)
                    return sanitized.toString()
                }
                appendSpaces(sanitized, end + 3 - index)
                state.inTextBlock = false
                index = end + 3
                continue
            }

            if (rawLine.startsWith('//', index)) {
                appendSpaces(sanitized, rawLine.length() - index)
                return sanitized.toString()
            }
            if (rawLine.startsWith('/*', index)) {
                appendSpaces(sanitized, 2)
                state.inBlockComment = true
                index += 2
                continue
            }
            if (rawLine.startsWith('"""', index)) {
                appendSpaces(sanitized, 3)
                state.inTextBlock = true
                index += 3
                continue
            }

            char current = rawLine.charAt(index)
            if (current == '"' as char || current == '\'' as char) {
                index = sanitizeQuotedLiteral(rawLine, sanitized, index, current)
                continue
            }

            sanitized.append(current)
            index++
        }
        return sanitized.toString()
    }

    private static int sanitizeQuotedLiteral(
            String rawLine,
            StringBuilder sanitized,
            int start,
            char quote
    ) {
        sanitized.append(' ')
        int index = start + 1
        boolean escaped = false
        while (index < rawLine.length()) {
            char current = rawLine.charAt(index)
            sanitized.append(' ')
            index++
            if (escaped) {
                escaped = false
            } else if (current == '\\' as char) {
                escaped = true
            } else if (current == quote) {
                break
            }
        }
        index
    }

    private static void appendSpaces(StringBuilder builder, int count) {
        for (int index = 0; index < count; index++) {
            builder.append(' ')
        }
    }

    private static final class SourceState {
        boolean inBlockComment
        boolean inTextBlock
    }
}
