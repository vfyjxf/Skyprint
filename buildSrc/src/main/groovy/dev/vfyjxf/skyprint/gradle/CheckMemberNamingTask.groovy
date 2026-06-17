package dev.vfyjxf.skyprint.gradle

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

abstract class CheckMemberNamingTask extends DefaultTask {

    private static final uppercaseIdentifier = ~/^[A-Z][A-Z0-9_]*$/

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
            throw new GradleException("Uppercase member names are not allowed:\n" + violations.join('\n'))
        }
    }

    void scanSource(File source, List<String> violations) {
        def lines = source.readLines('UTF-8')
        def enumDepth = -1
        def depth = 0
        def enumConstantsOpen = false
        def typeDepths = []

        lines.eachWithIndex { rawLine, index ->
            def lineNumber = index + 1
            def line = rawLine.replaceAll(/\/\/.*$/, '')
            def trimmed = line.trim()
            def inEnumConstantList = enumConstantsOpen && enumDepth >= 0

            if (trimmed =~ /\benum\s+\w+\b/) {
                enumDepth = depth
                enumConstantsOpen = true
                inEnumConstantList = true
            }

            if (enumConstantsOpen && enumDepth >= 0) {
                checkEnumConstantNames(source, lineNumber, trimmed, violations)
                if (trimmed.contains(';')) {
                    enumConstantsOpen = false
                }
            }

            if (isMemberFieldDeclaration(depth, typeDepths, inEnumConstantList, trimmed)) {
                checkFieldName(source, lineNumber, trimmed, violations)
            }

            def opensType = trimmed =~ /\b(class|interface|record|enum)\s+\w+/
            depth += line.count('{')
            depth -= line.count('}')
            if (opensType.find() && line.contains('{')) {
                typeDepths << depth
            }
            while (typeDepths && depth < typeDepths.last()) {
                typeDepths.remove(typeDepths.size() - 1)
            }
            if (enumDepth >= 0 && depth <= enumDepth && trimmed.contains('}')) {
                enumDepth = -1
                enumConstantsOpen = false
            }
        }
    }

    void checkEnumConstantNames(File source, int lineNumber, String trimmed, List<String> violations) {
        def constantsLine = trimmed.replaceAll(/\(.*?\)/, '')
        constantsLine.split(/[;,]/).each { token ->
            def match = token.trim() =~ /^([A-Za-z_$][A-Za-z0-9_$]*)\b/
            if (match.find()) {
                def name = match.group(1)
                if (name ==~ uppercaseIdentifier) {
                    violations << "${project.relativePath(source)}:${lineNumber}: enum constant '${name}' must use lowerCamelCase"
                }
            }
        }
    }

    static boolean isMemberFieldDeclaration(
            int depth,
            List<Integer> typeDepths,
            boolean inEnumConstantList,
            String trimmed
    ) {
        depth == (typeDepths ? typeDepths.last() : -1)
                && !inEnumConstantList
                && !trimmed.startsWith('//')
                && trimmed ==~ /.*[=;].*/
                && !(trimmed =~ /\b(class|interface|record|enum)\s+\w+/)
                && !trimmed.startsWith('package ')
                && !trimmed.startsWith('import ')
    }

    void checkFieldName(File source, int lineNumber, String trimmed, List<String> violations) {
        def declaration = trimmed.split(/[=;]/, 2)[0].trim()
        if (declaration.contains('(')) {
            return
        }
        def nameMatch = declaration =~ /([A-Za-z_$][A-Za-z0-9_$]*)\s*$/
        if (nameMatch.find()) {
            def name = nameMatch.group(1)
            if (name ==~ uppercaseIdentifier) {
                violations << "${project.relativePath(source)}:${lineNumber}: field '${name}' must use lowerCamelCase"
            }
        }
    }
}
