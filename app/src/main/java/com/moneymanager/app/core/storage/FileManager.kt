package com.moneymanager.app.core.storage

import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

/**
 * Low-level private file system manager scoped strictly under `rootDir` (typically `filesDir/secure-data`).
 *
 * Guarantees:
 * - Path traversal defense via canonical path validation.
 * - Atomic writes: write temp -> flush + fd.sync() -> validate output -> preserve previous valid file
 *   as `.bak` -> atomic move/rename over target.
 * - Never writes plaintext permanently or uses external/cache/shared storage.
 */
open class FileManager(
    val rootDir: File
) {
    val backupDir: File = File(rootDir, BACKUPS_DIR_NAME)

    init {
        if (!rootDir.exists()) {
            rootDir.mkdirs()
        }
        if (!backupDir.exists()) {
            backupDir.mkdirs()
        }
    }

    fun resolveSafe(relativePath: String): File {
        val normalized = normalizeRelativePath(relativePath)
        val rootCanonical = rootDir.canonicalFile
        val target = File(rootCanonical, normalized).canonicalFile
        val rootPrefix = if (rootCanonical.path.endsWith(File.separator)) {
            rootCanonical.path
        } else {
            rootCanonical.path + File.separator
        }
        if (!target.path.startsWith(rootPrefix)) {
            throw PathTraversalException("Refusing access outside private storage root: '$relativePath'")
        }
        return target
    }

    fun resolveBackupFile(relativePath: String): File {
        val normalized = normalizeRelativePath(relativePath)
        val backupCanonical = backupDir.canonicalFile
        val target = File(backupCanonical, "$normalized.bak").canonicalFile
        val prefix = if (backupCanonical.path.endsWith(File.separator)) {
            backupCanonical.path
        } else {
            backupCanonical.path + File.separator
        }
        if (!target.path.startsWith(prefix)) {
            throw PathTraversalException("Refusing backup access outside private storage root: '$relativePath'")
        }
        return target
    }

    fun exists(relativePath: String): Boolean = resolveSafe(relativePath).isFile

    fun backupExists(relativePath: String): Boolean = resolveBackupFile(relativePath).isFile

    fun readUtf8(relativePath: String): String {
        val file = resolveSafe(relativePath)
        if (!file.isFile) {
            throw MissingFileException("File does not exist: '$relativePath'")
        }
        return file.readText(StandardCharsets.UTF_8)
    }

    fun readBackupUtf8(relativePath: String): String {
        val file = resolveBackupFile(relativePath)
        if (!file.isFile) {
            throw MissingFileException("Backup file does not exist: '$relativePath'")
        }
        return file.readText(StandardCharsets.UTF_8)
    }

    /**
     * Atomically writes encrypted JSON content to [relativePath]:
     * 1. Writes content to sibling temp file.
     * 2. Flushes and fsyncs the temp file descriptor.
     * 3. Invokes [validateWrittenContent] to verify decryptability/integrity before touching live file.
     * 4. If an existing file is present and passes [isPreviousValid], saves it into `.backups/<path>.bak`.
     * 5. Atomically moves temp file into [relativePath].
     */
    fun writeAtomicUtf8(
        relativePath: String,
        content: String,
        validateWrittenContent: (String) -> Unit,
        isPreviousValid: (String) -> Boolean
    ) {
        val target = resolveSafe(relativePath)
        target.parentFile?.mkdirs()
        val tempFile = File(target.parentFile, "${target.name}.tmp.${UUID.randomUUID()}")
        try {
            FileOutputStream(tempFile).use { fos ->
                val bytes = content.toByteArray(StandardCharsets.UTF_8)
                fos.write(bytes)
                fos.flush()
                fos.fd.sync()
            }

            // Re-read & validate what actually landed on disk before replacing live file.
            val written = tempFile.readText(StandardCharsets.UTF_8)
            validateWrittenContent(written)

            // Preserve a known-good previous version before replacement.
            if (target.isFile) {
                val previous = runCatching { target.readText(StandardCharsets.UTF_8) }.getOrNull()
                if (previous != null && isPreviousValid(previous)) {
                    val backupFile = resolveBackupFile(relativePath)
                    backupFile.parentFile?.mkdirs()
                    writeRawTempAndMove(backupFile, previous)
                }
            }

            moveAtomically(tempFile, target)
        } catch (t: Throwable) {
            if (tempFile.exists()) {
                tempFile.delete()
            }
            throw t
        }
    }

    fun deleteFile(relativePath: String, deleteBackup: Boolean = false): Boolean {
        val target = resolveSafe(relativePath)
        val deleted = if (target.exists()) target.delete() else false
        if (deleteBackup) {
            val bak = resolveBackupFile(relativePath)
            if (bak.exists()) bak.delete()
        }
        return deleted
    }

    /**
     * Preserves a corrupted file by renaming it to `<name>.corrupt.<timestamp>` so
     * forensic data is never silently overwritten or lost.
     */
    fun quarantineCorruptedFile(relativePath: String, timestampTag: String): File? {
        val target = resolveSafe(relativePath)
        if (!target.isFile) return null
        val quarantine = File(target.parentFile, "${target.name}.corrupt.$timestampTag")
        return try {
            moveAtomically(target, quarantine)
            quarantine
        } catch (_: Exception) {
            null
        }
    }

    fun restoreFromBackup(relativePath: String, validateBackupContent: (String) -> Unit) {
        val backupFile = resolveBackupFile(relativePath)
        if (!backupFile.isFile) {
            throw MissingFileException("No recovery backup found for '$relativePath'.")
        }
        val backupContent = backupFile.readText(StandardCharsets.UTF_8)
        validateBackupContent(backupContent)
        val target = resolveSafe(relativePath)
        target.parentFile?.mkdirs()
        writeRawTempAndMove(target, backupContent)
    }

    fun listEncryptedFiles(): List<String> {
        if (!rootDir.exists()) return emptyList()
        val rootPath = rootDir.canonicalFile.toPath()
        return rootDir.walkTopDown()
            .filter { file ->
                file.isFile &&
                    !isInsideHiddenDir(file) &&
                    file.name.endsWith(".enc")
            }
            .map { file ->
                rootPath.relativize(file.canonicalFile.toPath()).toString().replace('\\', '/')
            }
            .sorted()
            .toList()
    }

    fun listFilesInDir(relativeDir: String): List<String> {
        val dir = resolveSafe(relativeDir)
        if (!dir.isDirectory) return emptyList()
        val rootPath = rootDir.canonicalFile.toPath()
        return dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".enc") }
            ?.map { rootPath.relativize(it.canonicalFile.toPath()).toString().replace('\\', '/') }
            ?.sorted()
            .orEmpty()
    }

    fun cleanupOrphanedTempFiles(): Int {
        if (!rootDir.exists()) return 0
        var removed = 0
        rootDir.walkTopDown()
            .filter { it.isFile && it.name.contains(".tmp.") }
            .forEach { file ->
                if (file.delete()) removed++
            }
        return removed
    }

    fun hasAnyEncryptedData(): Boolean = listEncryptedFiles().isNotEmpty()

    fun wipeAll() {
        if (rootDir.exists()) {
            rootDir.deleteRecursively()
        }
        rootDir.mkdirs()
        backupDir.mkdirs()
    }

    fun deleteSubDirectory(relativeSubDir: String): Boolean {
        val dir = resolveSafe(relativeSubDir)
        if (!dir.exists()) return true
        return dir.deleteRecursively()
    }

    fun normalizeRelativePath(relativePath: String): String {
        val cleaned = relativePath.replace('\\', '/').trim().trimStart('/')
        require(cleaned.isNotBlank()) { "Relative path must not be blank." }
        require(!cleaned.contains("..")) { "Relative path must not contain '..': '$relativePath'" }
        return cleaned
    }

    private fun isInsideHiddenDir(file: File): Boolean {
        val rel = rootDir.canonicalFile.toPath().relativize(file.canonicalFile.toPath()).toString()
        val segments = rel.split(File.separatorChar, '/')
        return segments.any { it.startsWith(".") }
    }

    private fun writeRawTempAndMove(destination: File, content: String) {
        val temp = File(destination.parentFile, "${destination.name}.tmp.${UUID.randomUUID()}")
        try {
            FileOutputStream(temp).use { fos ->
                fos.write(content.toByteArray(StandardCharsets.UTF_8))
                fos.flush()
                fos.fd.sync()
            }
            moveAtomically(temp, destination)
        } catch (t: Throwable) {
            if (temp.exists()) temp.delete()
            throw t
        }
    }

    private fun moveAtomically(source: File, target: File) {
        try {
            Files.move(
                source.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(
                source.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING
            )
        }
    }

    companion object {
        const val SECURE_DATA_DIR_NAME = "secure-data"
        const val BACKUPS_DIR_NAME = ".backups"
    }
}
