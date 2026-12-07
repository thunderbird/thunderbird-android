package net.thunderbird.gradle.plugin.quality.spotless

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.FileTime
import java.nio.file.attribute.PosixFileAttributeView
import java.nio.file.attribute.PosixFilePermission
import java.nio.file.attribute.UserDefinedFileAttributeView
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WriteMarkdownSymlinksTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `given a read-only link target when staging then copies stay writable`() {
        // Arrange
        val fixture = fixture()
        Files.setPosixFilePermissions(fixture.target, setOf(PosixFilePermission.OWNER_READ))
        val project = ProjectBuilder.builder().withProjectDir(fixture.root.toFile()).build()
        val testSubject = project.tasks.register("stage", StageMarkdownSymlinksTask::class.java).get().apply {
            sourceDirectory.set(fixture.root.toFile())
            sourceFiles.from(fixture.link.toFile())
            stagedDirectory.set(fixture.staged.toFile())
            snapshotDirectory.set(fixture.snapshot.toFile())
        }

        // Act
        testSubject.stage()

        // Assert
        for (copy in listOf(fixture.staged, fixture.snapshot).map { it.resolve("link.md") }) {
            assertThat(Files.readString(copy)).isEqualTo(UNFORMATTED)
            assertThat(Files.getPosixFilePermissions(copy).contains(PosixFilePermission.OWNER_WRITE)).isTrue()
        }
        assertThat(Files.getPosixFilePermissions(fixture.target)).isEqualTo(setOf(PosixFilePermission.OWNER_READ))
    }

    @Test
    fun `given a hard-linked target when writing then both links retain the same inode and content`() {
        // Arrange
        val fixture = fixture()
        val hardLink = Files.createLink(fixture.target.resolveSibling("hard-link.md"), fixture.target)
        val fileKey = Files.readAttributes(fixture.target, BasicFileAttributes::class.java).fileKey()
        val linkDestination = Files.readSymbolicLink(fixture.link)

        // Act
        fixture.testSubject.execute(fixture.task)

        // Assert
        assertThat(Files.readString(fixture.target)).isEqualTo(FORMATTED)
        assertThat(Files.readString(hardLink)).isEqualTo(FORMATTED)
        assertThat(Files.isSameFile(fixture.target, hardLink)).isTrue()
        assertThat(Files.readAttributes(fixture.target, BasicFileAttributes::class.java).fileKey()).isEqualTo(fileKey)
        assertThat(Files.isSymbolicLink(fixture.link)).isTrue()
        assertThat(Files.readSymbolicLink(fixture.link)).isEqualTo(linkDestination)
        assertThat(fixture.task.didWork).isTrue()
        assertThat(Files.newDirectoryStream(fixture.backups).use { it.iterator().hasNext() }).isFalse()
    }

    @Test
    fun `given a target with permissions when writing then permissions are preserved`() {
        // Arrange
        val fixture = fixture()
        assumeTrue(Files.getFileAttributeView(fixture.target, PosixFileAttributeView::class.java) != null)
        val permissions = setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)
        Files.setPosixFilePermissions(fixture.target, permissions)

        // Act
        fixture.testSubject.execute(fixture.task)

        // Assert
        assertThat(Files.getPosixFilePermissions(fixture.target)).isEqualTo(permissions)
        assertThat(Files.readString(fixture.target)).isEqualTo(FORMATTED)
    }

    @Test
    fun `given a target with extended attributes when writing then attributes are preserved`() {
        // Arrange
        val fixture = fixture()
        val store = Files.getFileStore(fixture.target)
        assumeTrue(store.supportsFileAttributeView(UserDefinedFileAttributeView::class.java))
        val attributes = Files.getFileAttributeView(fixture.target, UserDefinedFileAttributeView::class.java)
        val value = "metadata".toByteArray()
        attributes.write("test", ByteBuffer.wrap(value))

        // Act
        fixture.testSubject.execute(fixture.task)

        // Assert
        val actual = ByteBuffer.allocate(attributes.size("test"))
        attributes.read("test", actual)
        assertThat(actual.array().toList()).isEqualTo(value.toList())
        assertThat(Files.readString(fixture.target)).isEqualTo(FORMATTED)
    }

    @Test
    fun `given a writable target in a non-writable directory when writing then content is updated`() {
        // Arrange
        val fixture = fixture()
        val directory = fixture.target.parent
        assumeTrue(Files.getFileAttributeView(directory, PosixFileAttributeView::class.java) != null)
        val permissions = Files.getPosixFilePermissions(directory)
        try {
            Files.setPosixFilePermissions(
                directory,
                permissions - setOf(
                    PosixFilePermission.OWNER_WRITE,
                    PosixFilePermission.GROUP_WRITE,
                    PosixFilePermission.OTHERS_WRITE,
                ),
            )
            assumeTrue(!Files.isWritable(directory) && Files.isWritable(fixture.target))

            // Act
            fixture.testSubject.execute(fixture.task)

            // Assert
            assertThat(Files.readString(fixture.target)).isEqualTo(FORMATTED)
            assertThat(fixture.task.didWork).isTrue()
        } finally {
            Files.setPosixFilePermissions(directory, permissions)
        }
    }

    @Test
    fun `given unchanged content when writing then target is not modified`() {
        // Arrange
        val fixture = fixture()
        Files.writeString(fixture.target, FORMATTED)
        val timestamp = FileTime.fromMillis(1_000_000_000L)
        Files.setLastModifiedTime(fixture.target, timestamp)

        // Act
        fixture.testSubject.execute(fixture.task)

        // Assert
        assertThat(Files.getLastModifiedTime(fixture.target)).isEqualTo(timestamp)
        assertThat(Files.readString(fixture.target)).isEqualTo(FORMATTED)
        assertThat(fixture.task.didWork).isFalse()
    }

    @Test
    fun `given a target changed after staging when writing then newer content is preserved`() {
        // Arrange
        val fixture = fixture()
        val newerContent = "concurrent edit"
        Files.writeString(fixture.target, newerContent)

        // Act
        val failure = runCatching { fixture.testSubject.execute(fixture.task) }.exceptionOrNull()

        // Assert
        assertThat(failure is GradleException).isTrue()
        assertThat(failure?.message?.contains("changed after staging") == true).isTrue()
        assertThat(Files.readString(fixture.target)).isEqualTo(newerContent)
        assertThat(Files.exists(fixture.backups)).isFalse()
        assertThat(fixture.task.didWork).isFalse()
    }

    @Test
    fun `given unchanged formatter output when target changed then newer content is preserved`() {
        // Arrange
        val fixture = fixture()
        val newerContent = "concurrent edit"
        Files.writeString(fixture.staged.resolve("link.md"), UNFORMATTED)
        Files.writeString(fixture.target, newerContent)

        // Act
        fixture.testSubject.execute(fixture.task)

        // Assert
        assertThat(Files.readString(fixture.target)).isEqualTo(newerContent)
        assertThat(fixture.task.didWork).isFalse()
    }

    @Test
    fun `given formatted content already applied when writing then target is not modified again`() {
        // Arrange
        val fixture = fixture()
        Files.writeString(fixture.target, FORMATTED)
        val timestamp = FileTime.fromMillis(1_000_000_000L)
        Files.setLastModifiedTime(fixture.target, timestamp)

        // Act
        fixture.testSubject.execute(fixture.task)

        // Assert
        assertThat(Files.readString(fixture.target)).isEqualTo(FORMATTED)
        assertThat(Files.getLastModifiedTime(fixture.target)).isEqualTo(timestamp)
        assertThat(Files.exists(fixture.backups)).isFalse()
        assertThat(fixture.task.didWork).isFalse()
    }

    @Test
    fun `given a missing original snapshot when writing then target is not modified`() {
        // Arrange
        val fixture = fixture()
        Files.delete(fixture.snapshot.resolve("link.md"))

        // Act
        val failure = runCatching { fixture.testSubject.execute(fixture.task) }.exceptionOrNull()

        // Assert
        assertThat(failure is GradleException).isTrue()
        assertThat(failure?.message?.contains("snapshot is missing") == true).isTrue()
        assertThat(Files.readString(fixture.target)).isEqualTo(UNFORMATTED)
        assertThat(Files.exists(fixture.backups)).isFalse()
    }

    @Test
    fun `given an unwritable target when writing then original content remains in a private backup`() {
        // Arrange
        val fixture = fixture()
        assumeTrue(Files.getFileAttributeView(fixture.target, PosixFileAttributeView::class.java) != null)
        val permissions = Files.getPosixFilePermissions(fixture.target)
        try {
            Files.setPosixFilePermissions(fixture.target, setOf(PosixFilePermission.OWNER_READ))
            assumeTrue(!Files.isWritable(fixture.target))

            // Act
            val failure = runCatching { fixture.testSubject.execute(fixture.task) }.exceptionOrNull()

            // Assert
            assertThat(failure is GradleException).isTrue()
            assertThat(Files.readString(fixture.target)).isEqualTo(UNFORMATTED)
            val backups = Files.newDirectoryStream(fixture.backups).use { it.toList() }
            assertThat(backups.size).isEqualTo(1)
            val backup = backups.single()
            assertThat(Files.readString(backup)).isEqualTo(UNFORMATTED)
            assertThat(Files.getPosixFilePermissions(backup)).isEqualTo(
                setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE),
            )
            assertThat(failure?.message?.contains(backup.toString()) == true).isTrue()
        } finally {
            Files.setPosixFilePermissions(fixture.target, permissions)
        }
    }

    @Test
    fun `given removed broken or regular originals when writing then they are not changed`() {
        // Arrange
        val fixture = fixture()
        Files.delete(fixture.link)
        Files.writeString(fixture.link, "regular")
        Files.writeString(fixture.staged.resolve("broken.md"), FORMATTED)
        Files.createSymbolicLink(fixture.root.resolve("broken.md"), fixture.root.resolve("missing.md"))
        Files.writeString(fixture.staged.resolve("removed.md"), FORMATTED)

        // Act
        fixture.testSubject.execute(fixture.task)

        // Assert
        assertThat(Files.readString(fixture.link)).isEqualTo("regular")
        assertThat(Files.readString(fixture.target)).isEqualTo(UNFORMATTED)
        assertThat(Files.isSymbolicLink(fixture.root.resolve("broken.md"))).isTrue()
        assertThat(Files.exists(fixture.root.resolve("missing.md"))).isFalse()
        assertThat(Files.exists(fixture.root.resolve("removed.md"))).isFalse()
        assertThat(fixture.task.didWork).isFalse()
    }

    private fun fixture(): Fixture {
        assumeTrue(!System.getProperty("os.name").startsWith("Windows"))
        val root = temporaryFolder.newFolder("project").toPath()
        val staged = temporaryFolder.newFolder("staged").toPath()
        val snapshot = temporaryFolder.newFolder("snapshot").toPath()
        val targetDirectory = temporaryFolder.newFolder("target").toPath()
        val backups = temporaryFolder.root.toPath().resolve("backups")
        val target = Files.writeString(targetDirectory.resolve("target.md"), UNFORMATTED)
        val link = Files.createSymbolicLink(root.resolve("link.md"), target)
        Files.writeString(staged.resolve("link.md"), FORMATTED)
        Files.writeString(snapshot.resolve("link.md"), UNFORMATTED)
        val task = ProjectBuilder.builder().withProjectDir(root.toFile()).build().tasks.register("write").get()
        return Fixture(
            root,
            staged,
            snapshot,
            target,
            link,
            backups,
            task,
            WriteMarkdownSymlinks(root.toFile(), staged.toFile(), snapshot.toFile(), backups.toFile()),
        )
    }

    private data class Fixture(
        val root: Path,
        val staged: Path,
        val snapshot: Path,
        val target: Path,
        val link: Path,
        val backups: Path,
        val task: org.gradle.api.Task,
        val testSubject: WriteMarkdownSymlinks,
    )

    companion object {
        private const val UNFORMATTED = "unformatted content"
        private const val FORMATTED = "formatted\n"
    }
}
