package net.thunderbird.gradle.plugin.quality.spotless

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotEqualTo
import assertk.assertions.isTrue
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.GradleRunner
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SpotlessPluginTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `apply should format regular and linked markdown without replacing the link`() {
        // Arrange
        val projectDir = createProject()
        val target = temporaryFolder.newFile("context.md").apply { writeText(UNFORMATTED) }
        val link = createLink(projectDir, target)
        val destination = Files.readSymbolicLink(link.toPath())
        val regularFile = projectDir.resolve("GUIDE.md").apply { writeText(UNFORMATTED) }

        // Act
        runTask(projectDir, "spotlessApply")

        // Assert
        assertThat(Files.isSymbolicLink(link.toPath())).isTrue()
        assertThat(Files.readSymbolicLink(link.toPath())).isEqualTo(destination)
        assertThat(target.readText()).isEqualTo(projectDir.resolve("README.md").readText())
        assertThat(target.readText()).isNotEqualTo(UNFORMATTED)
        assertThat(Files.isSymbolicLink(regularFile.toPath())).isFalse()
        assertThat(regularFile.readText()).isEqualTo(target.readText())
        runTask(projectDir, "spotlessCheck")

        // A later edit must be checked and formatted through the same link.
        target.writeText(UNFORMATTED.replace("Heading", "Changed"))
        val dirtyContent = target.readText()
        runTask(projectDir, "spotlessFlexmarkCheck", expectFailure = true)
        assertThat(target.readText()).isEqualTo(dirtyContent)
        runTask(projectDir, "spotlessFlexmarkApply")
        assertThat(Files.readSymbolicLink(link.toPath())).isEqualTo(destination)
        assertThat(target.readText()).isNotEqualTo(dirtyContent)
        runTask(projectDir, "spotlessFlexmarkCheck")
    }

    @Test
    fun `check should report unformatted linked content without changing it`() {
        // Arrange
        val projectDir = createProject()
        val target = temporaryFolder.newFile("context.md").apply { writeText(UNFORMATTED) }
        val link = createLink(projectDir, target)
        val destination = Files.readSymbolicLink(link.toPath())

        // Act
        runTask(projectDir, "spotlessFlexmarkCheck", expectFailure = true)

        // Assert
        assertThat(Files.readSymbolicLink(link.toPath())).isEqualTo(destination)
        assertThat(target.readText()).isEqualTo(UNFORMATTED)
    }

    @Test
    fun `apply should preserve a linked target changed after staging`() {
        // Arrange
        val projectDir = createProject()
        val target = temporaryFolder.newFile("context.md").apply { writeText(UNFORMATTED) }
        createLink(projectDir, target)
        val escapedTargetPath = target.absolutePath.replace("\\", "\\\\").replace("'", "\\'")
        projectDir.resolve("build.gradle").appendText(
            """
            tasks.named('prepareSpotlessMarkdownSymlinks') {
                doLast { new File('$escapedTargetPath').text = 'edited after staging' }
            }
            """.trimIndent(),
        )

        // Act
        val result = runTask(projectDir, "spotlessFlexmarkApply", expectFailure = true)

        // Assert
        assertThat(result.output.contains("changed after staging")).isTrue()
        assertThat(target.readText()).isEqualTo("edited after staging")
    }

    @Test
    fun `IDE hook should format only selected regular and linked markdown files`() {
        // Arrange
        val projectDir = createProject()
        val target = temporaryFolder.newFile("context.md").apply { writeText(UNFORMATTED) }
        val link = createLink(projectDir, target)
        val destination = Files.readSymbolicLink(link.toPath())
        val selected = projectDir.resolve("SELECTED.md").apply { writeText(UNFORMATTED) }
        val otherTarget = temporaryFolder.newFile("other.md").apply { writeText(UNFORMATTED) }
        createLink(projectDir, otherTarget, "GUIDE.md")

        // Act
        runTask(
            projectDir,
            "spotlessApply",
            additionalArguments = listOf("-PspotlessIdeHook=${link.absolutePath},${selected.absolutePath}"),
        )

        // Assert
        assertThat(Files.isSymbolicLink(link.toPath())).isTrue()
        assertThat(target.readText()).isNotEqualTo(UNFORMATTED)
        assertThat(Files.readSymbolicLink(link.toPath())).isEqualTo(destination)
        assertThat(selected.readText()).isEqualTo(target.readText())
        assertThat(otherTarget.readText()).isEqualTo(UNFORMATTED)
        assertThat(projectDir.resolve("README.md").readText()).isEqualTo(UNFORMATTED)
    }

    @Test
    fun `apply should preserve arbitrary markdown links and nested duplicate filenames`() {
        // Arrange
        val projectDir = createProject()
        val links = listOf("GUIDE.md", "docs/first/README.md", "docs/second/README.md").mapIndexed { index, path ->
            val target = temporaryFolder.newFile("context-$index.md").apply {
                writeText(UNFORMATTED.replace("Heading", "Heading $index"))
            }
            createLink(projectDir, target, path) to target
        }
        val destinations = links.map { (link, _) -> Files.readSymbolicLink(link.toPath()) }
        val unmatchedTarget = temporaryFolder.newFile("unmatched.md").apply { writeText(UNFORMATTED) }
        createLink(projectDir, unmatchedTarget, "other/unmatched.md")

        // Act
        runTask(projectDir, "spotlessFlexmarkApply")

        // Assert
        val formatted = projectDir.resolve("README.md").readText()
        links.forEachIndexed { index, (link, target) ->
            assertThat(Files.isSymbolicLink(link.toPath())).isTrue()
            assertThat(Files.readSymbolicLink(link.toPath())).isEqualTo(destinations[index])
            assertThat(target.readText()).isEqualTo(formatted.replace("Heading", "Heading $index"))
        }
        assertThat(unmatchedTarget.readText()).isEqualTo(UNFORMATTED)
        runTask(projectDir, "spotlessFlexmarkCheck")
    }

    @Test
    fun `apply should write through chained links without replacing either link`() {
        // Arrange
        val projectDir = createProject()
        val target = temporaryFolder.newFile("context.md").apply { writeText(UNFORMATTED) }
        val intermediate = temporaryFolder.root.resolve("alias.md")
        assumeFalse(System.getProperty("os.name").startsWith("Windows"))
        Files.createSymbolicLink(intermediate.toPath(), target.toPath().fileName)
        val link = createLink(projectDir, intermediate, "docs/chained.md")
        val destination = Files.readSymbolicLink(link.toPath())

        // Act
        runTask(projectDir, "spotlessFlexmarkApply")

        // Assert
        assertThat(Files.readSymbolicLink(link.toPath())).isEqualTo(destination)
        assertThat(Files.readSymbolicLink(intermediate.toPath())).isEqualTo(target.toPath().fileName)
        assertThat(target.readText()).isEqualTo(projectDir.resolve("README.md").readText())
        runTask(projectDir, "spotlessFlexmarkCheck")
    }

    @Test
    fun `apply should discard staging for removed and broken links without recreating them`() {
        // Arrange
        val projectDir = createProject()
        val removedTarget = temporaryFolder.newFile("removed.md").apply { writeText(UNFORMATTED) }
        val removedLink = createLink(projectDir, removedTarget)
        val brokenTarget = temporaryFolder.newFile("broken.md").apply { writeText(UNFORMATTED) }
        val brokenLink = createLink(projectDir, brokenTarget, "GUIDE.md")
        val destination = Files.readSymbolicLink(brokenLink.toPath())
        runTask(projectDir, "spotlessFlexmarkApply")
        Files.delete(removedLink.toPath())
        removedTarget.writeText(UNFORMATTED)
        Files.delete(brokenTarget.toPath())
        val readme = projectDir.resolve("README.md").apply { writeText(UNFORMATTED) }

        // Act
        runTask(projectDir, "spotlessApply")
        runTask(projectDir, "spotlessCheck")

        // Assert
        assertThat(Files.exists(removedLink.toPath(), LinkOption.NOFOLLOW_LINKS)).isFalse()
        assertThat(removedTarget.readText()).isEqualTo(UNFORMATTED)
        assertThat(Files.readSymbolicLink(brokenLink.toPath())).isEqualTo(destination)
        assertThat(brokenTarget.exists()).isFalse()
        assertThat(readme.readText()).isNotEqualTo(UNFORMATTED)
    }

    @Test
    fun `repeated apply should preserve immutable markdown link targets without locking staged copies`() {
        assumeTrue(System.getProperty("os.name").startsWith("Mac"))

        // Arrange
        val projectDir = createProject()
        val target = temporaryFolder.newFile("context.md").apply { writeText(UNFORMATTED) }
        val link = createLink(projectDir, target, "docs/linked.md")
        val destination = Files.readSymbolicLink(link.toPath())
        runTask(projectDir, "spotlessApply")
        val formatted = target.readText()

        withImmutableFile(target) {
            // Act
            runTask(projectDir, "spotlessApply", additionalArguments = listOf("--rerun-tasks"))
            runTask(projectDir, "spotlessApply", additionalArguments = listOf("--rerun-tasks"))

            // Assert
            assertThat(Files.isSymbolicLink(link.toPath())).isTrue()
            assertThat(Files.readSymbolicLink(link.toPath())).isEqualTo(destination)
            assertThat(target.readText()).isEqualTo(formatted)
            assertThat(runMacCommand("stat", "-f", "%Sf", target.absolutePath).contains("uchg")).isTrue()
            runTask(projectDir, "spotlessCheck")
        }
    }

    @Test
    fun `module markdown targets should preserve symlinks too`() {
        // Arrange
        val projectDir = createProject()
        projectDir.resolve("settings.gradle").appendText("include 'module'\n")
        val moduleDir = projectDir.resolve("module").apply { mkdirs() }
        moduleDir.resolve("build.gradle").writeText(projectDir.resolve("build.gradle").readText())
        val target = temporaryFolder.newFile("context.md").apply { writeText(UNFORMATTED) }
        val link = createLink(moduleDir, target, "GUIDE.md")
        val destination = Files.readSymbolicLink(link.toPath())
        val unmatchedTarget = temporaryFolder.newFile("unmatched.md").apply { writeText(UNFORMATTED) }
        createLink(moduleDir, unmatchedTarget, "docs/unmatched.md")

        // Act
        runTask(projectDir, ":module:spotlessFlexmarkApply")

        // Assert
        assertThat(Files.readSymbolicLink(link.toPath())).isEqualTo(destination)
        assertThat(target.readText()).isNotEqualTo(UNFORMATTED)
        assertThat(unmatchedTarget.readText()).isEqualTo(UNFORMATTED)
        runTask(projectDir, ":module:spotlessFlexmarkCheck")
    }

    private fun withImmutableFile(file: File, action: () -> Unit) {
        try {
            runMacCommand("chflags", "uchg", file.absolutePath)
            action()
        } finally {
            // Copies can inherit uchg too; unlock only this test's fixtures before JUnit removes them.
            runMacCommand("chflags", "-R", "nouchg", temporaryFolder.root.absolutePath)
        }
    }

    private fun runMacCommand(vararg command: String): String {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        assertThat(process.waitFor(), name = "Exit code for ${command.joinToString(" ")}: $output").isEqualTo(0)
        return output.trim()
    }

    private fun createProject(): File = temporaryFolder.newFolder("project").canonicalFile.apply {
        resolve("settings.gradle").writeText("rootProject.name = 'spotless-test'\n")
        resolve("build.gradle").writeText(
            """
            plugins {
                id 'net.thunderbird.gradle.plugin.quality.spotless'
            }
            repositories { mavenCentral() }
            """.trimIndent() + "\n",
        )
        resolve(".editorconfig").writeText("root = true\n")
        resolve("README.md").writeText(UNFORMATTED)
    }

    private fun createLink(projectDir: File, target: File, path: String = "AGENTS.local.md"): File {
        assumeFalse(System.getProperty("os.name").startsWith("Windows"))
        val link = projectDir.resolve(path)
        link.parentFile.mkdirs()
        Files.createSymbolicLink(link.toPath(), link.parentFile.toPath().relativize(target.toPath()))
        return link
    }

    private fun runTask(
        projectDir: File,
        task: String,
        expectFailure: Boolean = false,
        additionalArguments: List<String> = emptyList(),
    ): BuildResult {
        val arguments = listOf(task, "--configuration-cache", "--stacktrace") + additionalArguments
        val testSubject = GradleRunner.create()
            .withProjectDir(projectDir)
            .withPluginClasspath()
            .withArguments(arguments)
        return if (expectFailure) testSubject.buildAndFail() else testSubject.build()
    }

    private companion object {
        const val UNFORMATTED = "#    Heading\n\n\n"
    }
}
