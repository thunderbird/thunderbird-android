package net.thunderbird.gradle.plugin.quality.spotless

import java.io.File
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.PosixFileAttributeView
import java.nio.file.attribute.PosixFilePermission
import javax.inject.Inject
import org.gradle.api.Action
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Task
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.UntrackedTask

/** Stages Markdown symlinks with their project-relative paths, leaving the links untouched. */
@UntrackedTask(because = "spotlessFlexmarkApply formats the staged copies in place, so they are always restaged")
abstract class StageMarkdownSymlinksTask @Inject constructor(
    private val fileSystemOperations: FileSystemOperations,
) : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceFiles: ConfigurableFileCollection

    @get:Internal
    abstract val sourceDirectory: DirectoryProperty

    @get:OutputDirectory
    abstract val stagedDirectory: DirectoryProperty

    @get:OutputDirectory
    abstract val snapshotDirectory: DirectoryProperty

    @TaskAction
    fun stage() {
        val root = sourceDirectory.get().asFile.toPath()
        val stagedRoot = stagedDirectory.get().asFile.toPath()
        val snapshotRoot = snapshotDirectory.get().asFile.toPath()
        // Drop stale copies when links disappear, become regular files, or become broken.
        fileSystemOperations.delete { delete(stagedRoot, snapshotRoot) }
        Files.createDirectories(stagedRoot)
        Files.createDirectories(snapshotRoot)
        sourceFiles.forEach { file ->
            val source = file.toPath()
            if (Files.isRegularFile(source)) {
                val relative = root.relativize(source)
                require(!relative.startsWith("..")) { "Markdown sources must be within the project directory" }
                val staged = stagedRoot.resolve(relative)
                val snapshot = snapshotRoot.resolve(relative)
                Files.createDirectories(staged.parent)
                Files.createDirectories(snapshot.parent)
                // Copy only the bytes: Files.copy can carry over file flags such as macOS uchg.
                Files.write(snapshot, Files.readAllBytes(source))
                Files.write(staged, Files.readAllBytes(snapshot))
            }
        }
    }
}

/** Writes successfully formatted copies through their original links, without replacing those links. */
internal class WriteMarkdownSymlinks(
    private val sourceDirectory: File,
    private val stagedDirectory: File,
    private val snapshotDirectory: File,
    private val backupDirectory: File,
) : Action<Task> {
    override fun execute(task: Task) {
        val root = sourceDirectory.toPath()
        val stagedRoot = stagedDirectory.toPath()
        val snapshotRoot = snapshotDirectory.toPath()
        Files.walk(stagedRoot).use { paths ->
            paths.filter { Files.isRegularFile(it) }.forEach { staged ->
                val original = root.resolve(stagedRoot.relativize(staged))
                if (Files.isSymbolicLink(original) && Files.isRegularFile(original)) {
                    val target = original.toRealPath()
                    val snapshot = snapshotRoot.resolve(stagedRoot.relativize(staged))
                    if (Files.mismatch(staged, target) == -1L ||
                        (Files.isRegularFile(snapshot) && Files.mismatch(staged, snapshot) == -1L)
                    ) {
                        return@forEach
                    }
                    if (!Files.isRegularFile(snapshot)) {
                        throw GradleException(
                            "Markdown original snapshot is missing for '$original'; refusing to overwrite the target.",
                        )
                    }
                    if (Files.mismatch(snapshot, target) != -1L) {
                        throw targetChangedException(original)
                    }

                    val backup = createBackup(target)
                    if (Files.mismatch(snapshot, target) != -1L || Files.mismatch(snapshot, backup) != -1L) {
                        Files.deleteIfExists(backup)
                        throw targetChangedException(original)
                    }
                    try {
                        writeInPlace(staged, target)
                    } catch (exception: Exception) {
                        throw GradleException(
                            "Failed to write formatted Markdown to '$target'; " +
                                "original content is preserved at '$backup'.",
                            exception,
                        )
                    }
                    Files.deleteIfExists(backup)
                    task.didWork = true
                }
            }
        }
    }

    private fun targetChangedException(original: Path) = GradleException(
        "Markdown symlink target changed after staging for '$original'; refusing to overwrite it.",
    )

    private fun createBackup(target: Path): Path {
        val directory = backupDirectory.toPath()
        Files.createDirectories(directory)
        val backup = Files.createTempFile(directory, "markdown-symlink-", ".backup")
        try {
            if (Files.getFileAttributeView(backup, PosixFileAttributeView::class.java) != null) {
                Files.setPosixFilePermissions(
                    backup,
                    setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE),
                )
            }
            Files.newInputStream(target).use { input ->
                FileChannel.open(backup, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING).use { output ->
                    input.copyTo(Channels.newOutputStream(output))
                    output.force(true)
                }
            }
            return backup
        } catch (exception: Exception) {
            try {
                Files.deleteIfExists(backup)
            } catch (cleanupException: Exception) {
                exception.addSuppressed(cleanupException)
            }
            throw GradleException(
                "Unable to create a recovery backup for '$target'; refusing to modify it. " +
                    "Partial recovery data, if present, is at '$backup'.",
                exception,
            )
        }
    }

    /** Writes through the existing file to preserve its identity and metadata. */
    private fun writeInPlace(source: Path, target: Path) {
        Files.newInputStream(source).use { input ->
            Files.newOutputStream(
                target,
                StandardOpenOption.WRITE,
                StandardOpenOption.TRUNCATE_EXISTING,
            ).use { output ->
                input.copyTo(output)
            }
        }
    }
}
