package net.thunderbird.gradle.plugin.quality.spotless

import com.diffplug.gradle.spotless.SpotlessExtension
import java.nio.file.Files
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.register

/**
 * A Gradle plugin to configure Spotless code formatting for Kotlin, Kotlin Gradle scripts, Markdown,
 * and miscellaneous files like .gitignore.
 */
class SpotlessPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.diffplug.spotless")

            if (this == rootProject) {
                configureSpotlessRoot()
                configureSpotlessMarkdown("*.md", "docs/*.md", "docs/**/*.md")
            } else {
                configureSpotless()
                configureSpotlessMarkdown("*.md")
            }
        }
    }

    @Suppress("UnstableApiUsage")
    private fun Project.configureSpotless() {
        extensions.configure<SpotlessExtension> {
            kotlin {
                target(
                    "src/*/kotlin/*.kt",
                    "src/*/kotlin/**/*.kt",
                )

                ktlint()
                    .setEditorConfigPath("${isolated.rootProject.projectDirectory}/.editorconfig")
                    .editorConfigOverride(kotlinEditorConfigOverride)
            }

            kotlinGradle {
                target(
                    "*.gradle.kts",
                )

                ktlint()
                    .setEditorConfigPath("${isolated.rootProject.projectDirectory}/.editorconfig")
                    .editorConfigOverride(
                        mapOf(
                            "ktlint_code_style" to "intellij_idea",
                            "ktlint_standard_function-expression-body" to "disabled",
                            "ktlint_standard_function-signature" to "disabled",
                        ),
                    )
            }

            format("misc") {
                target(".gitignore")
                trimTrailingWhitespace()
            }
        }
    }

    @Suppress("UnstableApiUsage")
    private fun Project.configureSpotlessRoot() {
        extensions.configure<SpotlessExtension> {
            kotlin {
                target(
                    "build-plugin/plugin/src/*/kotlin/*.kt",
                    "build-plugin/plugin/src/*/kotlin/**/*.kt",
                )
                ktlint()
                    .setEditorConfigPath("${isolated.rootProject.projectDirectory}/.editorconfig")
                    .editorConfigOverride(kotlinEditorConfigOverride)
            }

            kotlinGradle {
                target(
                    "*.gradle.kts",
                    "build-plugin/*.gradle.kts",
                    "build-plugin/plugin/*.gradle.kts",
                )

                ktlint()
                    .setEditorConfigPath("${isolated.rootProject.projectDirectory}/.editorconfig")
                    .editorConfigOverride(
                        mapOf(
                            "ktlint_code_style" to "intellij_idea",
                            "ktlint_standard_function-expression-body" to "disabled",
                            "ktlint_standard_function-signature" to "disabled",
                        ),
                    )
            }

            format("misc") {
                target(".gitignore")
                trimTrailingWhitespace()
            }
        }
    }

    private fun Project.configureSpotlessMarkdown(vararg patterns: String) {
        val markdownFiles = fileTree(layout.projectDirectory) {
            include(*patterns)
            // A FileCollection target bypasses the excludes Spotless applies to String patterns.
            exclude("**/build/**", "**/.gradle/**", "**/node_modules/**")
        }
        val symlinks = markdownFiles.matching {
            exclude {
                !it.isDirectory && (!Files.isSymbolicLink(it.file.toPath()) || !Files.isRegularFile(it.file.toPath()))
            }
        }
        val regularFiles = markdownFiles.matching {
            exclude { !it.isDirectory && Files.isSymbolicLink(it.file.toPath()) }
        }
        if (providers.gradleProperty("spotlessIdeHook").isPresent) {
            extensions.configure<SpotlessExtension> {
                flexmark {
                    // The IDE hook writes through links and matches the original path, not staged copies.
                    target(regularFiles, symlinks)
                    flexmark()
                }
            }
            return
        }
        val stagedPath = layout.buildDirectory.dir("spotless-markdown-symlinks")
        val snapshotPath = layout.buildDirectory.dir("spotless-markdown-symlink-snapshots")
        val backupPath = layout.buildDirectory.dir("spotless-markdown-symlink-backups")
        val prepareMarkdown = tasks.register<StageMarkdownSymlinksTask>("prepareSpotlessMarkdownSymlinks") {
            sourceDirectory.set(layout.projectDirectory)
            sourceFiles.from(symlinks)
            stagedDirectory.set(stagedPath)
            snapshotDirectory.set(snapshotPath)
        }
        val stagedDirectory = prepareMarkdown.flatMap { it.stagedDirectory }
        extensions.configure<SpotlessExtension> {
            flexmark {
                // Spotless replaces destination symlinks. Format regular copies, then write through the originals.
                target(regularFiles, files(stagedDirectory).asFileTree)
                flexmark()
            }
        }
        tasks.named("spotlessFlexmark") {
            dependsOn(prepareMarkdown)
        }
        tasks.named("spotlessFlexmarkApply") {
            doLast(
                WriteMarkdownSymlinks(
                    layout.projectDirectory.asFile,
                    stagedPath.get().asFile,
                    snapshotPath.get().asFile,
                    backupPath.get().asFile,
                ),
            )
        }
    }
}
