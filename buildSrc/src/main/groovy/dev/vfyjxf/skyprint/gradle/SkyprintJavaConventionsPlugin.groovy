package dev.vfyjxf.skyprint.gradle

import com.diffplug.gradle.spotless.SpotlessExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.testing.jacoco.plugins.JacocoPluginExtension
import org.gradle.testing.jacoco.tasks.JacocoReport

final class SkyprintJavaConventionsPlugin implements Plugin<Project> {

    @Override
    void apply(Project project) {
        project.pluginManager.apply('java-library')
        project.pluginManager.apply('jacoco')
        project.pluginManager.apply('com.diffplug.spotless')

        project.group = project.providers.gradleProperty('mod_group_id').get()
        project.version = project.providers.gradleProperty('mod_version').get()

        project.extensions.configure(JavaPluginExtension) { java ->
            java.toolchain.languageVersion = JavaLanguageVersion.of(project.providers.gradleProperty('java_version').get().toInteger())
            java.withSourcesJar()
        }

        project.tasks.withType(JavaCompile).configureEach { compile ->
            compile.options.encoding = 'UTF-8'
            compile.options.release = project.providers.gradleProperty('java_version').get().toInteger()
        }

        project.extensions.configure(SpotlessExtension) { spotless ->
            spotless.java {
                target 'src/*/java/**/*.java'
                importOrder('dev.vfyjxf.skyprint', 'com', 'net', 'org', 'java', 'javax', '')
                        .wildcardsLast()
                        .semanticSort()
                removeUnusedImports()
                removeWildcardImports()
                eclipse().configFile(project.rootProject.file('config/spotless/eclipse-java-format.xml'))
                trimTrailingWhitespace()
                endWithNewline()
            }
            spotless.groovyGradle {
                target '*.gradle'
                leadingTabsToSpaces(4)
                trimTrailingWhitespace()
                endWithNewline()
            }
        }

        project.dependencies.add(
                'testImplementation',
                "org.junit.jupiter:junit-jupiter:${project.providers.gradleProperty('junit_version').get()}"
        )
        project.dependencies.add('testRuntimeOnly', 'org.junit.platform:junit-platform-launcher')

        project.tasks.named('test') { test ->
            test.useJUnitPlatform()
            test.finalizedBy project.tasks.named('jacocoTestReport')
        }

        project.extensions.configure(JacocoPluginExtension) { jacoco ->
            jacoco.toolVersion = project.providers.gradleProperty('jacoco_version').get()
        }

        project.tasks.named('jacocoTestReport', JacocoReport) { report ->
            report.dependsOn project.tasks.named('test')
            report.reports {
                xml.required = true
                html.required = true
                csv.required = false
            }
        }

        def checkMemberNaming = project.tasks.register('checkMemberNaming', CheckMemberNamingTask) { task ->
            task.group = 'verification'
            task.description = 'Rejects all-uppercase project field names and enum constants.'
            task.sourceFiles.from(project.fileTree(project.projectDir) {
                include 'src/main/java/dev/vfyjxf/skyprint/**/*.java'
                include 'src/test/java/dev/vfyjxf/skyprint/**/*.java'
            })
        }
        def checkFullyQualifiedNames = project.tasks.register(
                'checkFullyQualifiedNames',
                CheckFullyQualifiedNamesTask
        ) { task ->
            task.group = 'verification'
            task.description = 'Rejects fully qualified Java type references in code; use imports instead.'
            task.sourceFiles.from(project.fileTree(project.projectDir) {
                include 'src/main/java/dev/vfyjxf/skyprint/**/*.java'
                include 'src/test/java/dev/vfyjxf/skyprint/**/*.java'
            })
        }
        project.tasks.named('check') {
            dependsOn checkMemberNaming
            dependsOn checkFullyQualifiedNames
        }
        project.tasks.matching { task ->
            task.name in ['spotlessApply', 'spotlessCheck', 'spotlessJavaApply', 'spotlessJavaCheck']
        }.configureEach {
            dependsOn checkFullyQualifiedNames
        }
    }
}
