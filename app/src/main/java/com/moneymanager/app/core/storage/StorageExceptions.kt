package com.moneymanager.app.core.storage

open class StorageException(message: String, cause: Throwable? = null) : Exception(message, cause)

class MissingFileException(message: String) : StorageException(message)
class CorruptedFileException(message: String, cause: Throwable? = null) : StorageException(message, cause)
class InvalidJsonException(message: String, cause: Throwable? = null) : StorageException(message, cause)
class InvalidEncryptionTagException(message: String, cause: Throwable? = null) : StorageException(message, cause)
class UnsupportedFileVersionException(message: String) : StorageException(message)
class KeyLostException(message: String, cause: Throwable? = null) : StorageException(message, cause)
class PathTraversalException(message: String) : StorageException(message)
class BackupIntegrityException(message: String, cause: Throwable? = null) : StorageException(message, cause)
class BackupPasswordException(message: String, cause: Throwable? = null) : StorageException(message, cause)
class BackupVersionException(message: String) : StorageException(message)

enum class FileHealthStatus {
    HEALTHY,
    MISSING,
    CORRUPTED,
    INVALID_TAG,
    INVALID_JSON,
    UNSUPPORTED_VERSION,
    KEY_LOST
}

data class FileHealthEntry(
    val relativePath: String,
    val status: FileHealthStatus,
    val hasValidBackup: Boolean,
    val message: String,
    val fileVersion: Int? = null
)

data class StorageHealthReport(
    val keyPresent: Boolean,
    val isHardwareBacked: Boolean,
    val keyLostWithExistingData: Boolean,
    val orphanedTempFilesRemoved: Int,
    val entries: List<FileHealthEntry>,
    val scannedAtIso: String
) {
    val hasIssues: Boolean
        get() = keyLostWithExistingData || entries.any {
            it.status != FileHealthStatus.HEALTHY && it.status != FileHealthStatus.MISSING
        }

    val corruptedFiles: List<FileHealthEntry>
        get() = entries.filter {
            it.status != FileHealthStatus.HEALTHY && it.status != FileHealthStatus.MISSING
        }
}
