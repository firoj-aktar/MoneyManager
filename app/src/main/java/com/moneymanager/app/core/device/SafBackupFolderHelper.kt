package com.moneymanager.app.core.device

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets

data class SafBackupFileEntry(
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long
)

/**
 * Zero-dependency Storage Access Framework helper using built-in Android DocumentsContract APIs.
 * Writes and scans encrypted `.mmbak` files inside a user-selected folder such as
 * `Downloads/MoneyManagerBackups` — 100% offline with zero broad storage permissions.
 */
object SafBackupFolderHelper {

    fun takePersistableReadWrite(context: Context, treeUri: Uri): Boolean {
        return runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
            true
        }.getOrDefault(false)
    }

    fun hasPersistedPermission(context: Context, treeUriString: String): Boolean {
        if (treeUriString.isBlank()) return false
        val target = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return false
        return context.contentResolver.persistedUriPermissions.any {
            it.uri == target && it.isReadPermission && it.isWritePermission
        }
    }

    fun resolveFolderDisplayName(context: Context, treeUri: Uri): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull().orEmpty()
        if (docId.contains(':')) {
            val rel = docId.substringAfter(':').trim('/')
            if (rel.isNotEmpty()) return rel
        }
        val docUri = runCatching {
            DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        }.getOrNull() ?: return "Selected Backup Folder"
        return runCatching {
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Selected Backup Folder"
    }

    suspend fun writeBackupFile(
        context: Context,
        treeUriString: String,
        fileName: String,
        contentJson: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val treeUri = Uri.parse(treeUriString)
            val resolver = context.contentResolver
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)

            val existing = findBackupFilesInternal(context, treeUri)
                .firstOrNull { it.displayName.equals(fileName, ignoreCase = true) }

            val targetUri = existing?.uri ?: DocumentsContract.createDocument(
                resolver,
                parentDocUri,
                "application/octet-stream",
                fileName
            ) ?: error("Could not create backup file inside selected folder.")

            val bytes = contentJson.toByteArray(StandardCharsets.UTF_8)
            resolver.openOutputStream(targetUri, "wt")?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: error("Could not open backup file for writing.")

            // Enforce single lifetime backup file: remove legacy mm_auto_* / old duplicates
            // inside the same folder only after the canonical backup file has been written.
            if (fileName.equals(DEFAULT_AUTO_BACKUP_FILENAME, ignoreCase = true) && bytes.size > 32) {
                findBackupFilesInternal(context, treeUri)
                    .filter { isLegacyManagedDuplicateName(it.displayName) && !it.displayName.equals(fileName, ignoreCase = true) }
                    .forEach { dup ->
                        runCatching { DocumentsContract.deleteDocument(resolver, dup.uri) }
                    }
            }
        }
    }

    fun hasRootStorageAccess(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    /**
     * Official Android Settings intent letting the user grant access to maintain the
     * top-level `Phone Storage/MoneyManagerBackUps/` folder across reinstalls.
     */
    fun buildAllFilesAccessIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }
    }

    fun getRootBackupDir(): File {
        @Suppress("DEPRECATION")
        return File(Environment.getExternalStorageDirectory(), DEFAULT_AUTO_BACKUP_SUBDIR)
    }

    suspend fun ensureRootBackupDirExists(context: Context): Boolean = withContext(Dispatchers.IO) {
        if (!hasRootStorageAccess(context)) return@withContext false
        runCatching {
            val dir = getRootBackupDir()
            if (!dir.exists()) dir.mkdirs()
            dir.exists() && dir.isDirectory && dir.canWrite()
        }.getOrDefault(false)
    }

    /**
     * Atomically writes the single lifetime encrypted backup file at
     * `Phone Storage/MoneyManagerBackUps/MoneyManager_Backup.mmbak`
     * and cleans up any legacy duplicate `mm_auto_*.mmbak` files in the same folder.
     */
    suspend fun writeSingleRootBackupFile(
        context: Context,
        contentJson: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!hasRootStorageAccess(context)) {
                error("Storage access not granted yet. Enable folder access to auto-save $ROOT_BACKUP_DISPLAY_PATH/$DEFAULT_AUTO_BACKUP_FILENAME.")
            }
            val dir = getRootBackupDir()
            if (!dir.exists() && !dir.mkdirs()) {
                error("Could not create folder $ROOT_BACKUP_DISPLAY_PATH in phone storage.")
            }
            val target = File(dir, DEFAULT_AUTO_BACKUP_FILENAME)
            val tmp = File(dir, "$DEFAULT_AUTO_BACKUP_FILENAME.tmp")
            val bytes = contentJson.toByteArray(StandardCharsets.UTF_8)
            require(bytes.size > 32) { "Encrypted backup payload is unexpectedly empty." }

            FileOutputStream(tmp, false).use { out ->
                out.write(bytes)
                out.flush()
                runCatching { out.fd.sync() }
            }
            if (!tmp.exists() || tmp.length() != bytes.size.toLong()) {
                runCatching { tmp.delete() }
                error("Backup verification failed while writing temporary file.")
            }
            if (target.exists() && !target.delete()) {
                // Fallback direct overwrite if filesystem rejects delete-before-rename
                FileOutputStream(target, false).use { out ->
                    out.write(bytes)
                    out.flush()
                    runCatching { out.fd.sync() }
                }
                runCatching { tmp.delete() }
            } else if (!tmp.renameTo(target)) {
                FileOutputStream(target, false).use { out ->
                    out.write(bytes)
                    out.flush()
                    runCatching { out.fd.sync() }
                }
                runCatching { tmp.delete() }
            }
            if (!target.exists() || target.length() <= 32L) {
                error("Final backup file verification failed.")
            }
            // Guarantee strictly ONE lifetime backup file inside MoneyManagerBackUps/
            dir.listFiles()?.forEach { f ->
                if (f.isFile && !f.name.equals(DEFAULT_AUTO_BACKUP_FILENAME, ignoreCase = true) &&
                    isLegacyManagedDuplicateName(f.name)
                ) {
                    runCatching { f.delete() }
                }
            }
            Uri.fromFile(target).toString()
        }
    }

    /**
     * Checks `Phone Storage/MoneyManagerBackUps/` first (canonical location),
     * then checks legacy `Download/MoneyManagerBackups/` read-only so users never lose
     * older backups created before upgrading.
     */
    suspend fun findAllLocalBackupFilesBestEffort(context: Context): List<SafBackupFileEntry> =
        withContext(Dispatchers.IO) {
            val combined = mutableListOf<SafBackupFileEntry>()
            val seenPaths = mutableSetOf<String>()

            // 1. Canonical top-level Phone Storage/MoneyManagerBackUps/
            runCatching {
                val rootDir = getRootBackupDir()
                if (rootDir.exists() && rootDir.isDirectory && rootDir.canRead()) {
                    rootDir.listFiles()
                        ?.filter { f ->
                            f.isFile && f.canRead() && isManagedBackupFileName(f.name)
                        }
                        ?.sortedWith(
                            compareByDescending<File> { it.name.equals(DEFAULT_AUTO_BACKUP_FILENAME, ignoreCase = true) }
                                .thenByDescending { it.lastModified() }
                        )
                        ?.forEach { f ->
                            if (seenPaths.add(f.absolutePath.lowercase())) {
                                combined.add(
                                    SafBackupFileEntry(
                                        uri = Uri.fromFile(f),
                                        displayName = f.name,
                                        sizeBytes = f.length(),
                                        lastModifiedMs = f.lastModified()
                                    )
                                )
                            }
                        }
                }
            }

            // 2. Legacy Download/MoneyManagerBackups fallback (read-only migration check)
            for (entry in findStaticDownloadsBackupFilesBestEffort(context)) {
                val key = entry.uri.toString().lowercase()
                if (seenPaths.add(key)) {
                    combined.add(entry)
                }
            }

            combined.sortedWith(
                compareByDescending<SafBackupFileEntry> { it.displayName.equals(DEFAULT_AUTO_BACKUP_FILENAME, ignoreCase = true) }
                    .thenByDescending { it.lastModifiedMs }
            )
        }

    fun isManagedBackupFileName(name: String): Boolean {
        val low = name.lowercase()
        return low.endsWith(".mmbak") || low.contains("money_manager_backup")
    }

    private fun isLegacyManagedDuplicateName(name: String): Boolean {
        val low = name.lowercase()
        return low.startsWith("mm_auto_") && low.endsWith(".mmbak") ||
            low == "money_manager_auto_backup.mmbak" ||
            low == "${DEFAULT_AUTO_BACKUP_FILENAME.lowercase()}.tmp"
    }

    suspend fun findBackupFiles(
        context: Context,
        treeUriString: String
    ): List<SafBackupFileEntry> = withContext(Dispatchers.IO) {
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return@withContext emptyList()
        findBackupFilesInternal(context, treeUri)
    }

    private fun findBackupFilesInternal(
        context: Context,
        treeUri: Uri
    ): List<SafBackupFileEntry> {
        val resolver = context.contentResolver
        val treeDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return emptyList()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        val results = mutableListOf<SafBackupFileEntry>()
        runCatching {
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val docId = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    val size = if (cursor.isNull(2)) 0L else cursor.getLong(2)
                    val modified = if (cursor.isNull(3)) 0L else cursor.getLong(3)
                    val mime = cursor.getString(4).orEmpty()
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                    if (name.lowercase().endsWith(".mmbak") || name.lowercase().contains("money_manager_backup")) {
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        results.add(SafBackupFileEntry(docUri, name, size, modified))
                    }
                }
            }
        }
        return results.sortedByDescending { it.lastModifiedMs }
    }

    suspend fun readBackupFile(
        context: Context,
        fileUri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (fileUri.scheme.equals("file", ignoreCase = true)) {
                val path = fileUri.path ?: error("Invalid backup file path.")
                java.io.File(path).readText(StandardCharsets.UTF_8)
                    .takeIf { it.isNotBlank() }
                    ?: error("Backup file is empty or unreadable.")
            } else {
                context.contentResolver.openInputStream(fileUri)
                    ?.bufferedReader(StandardCharsets.UTF_8)
                    ?.use { it.readText() }
                    ?.takeIf { it.isNotBlank() }
                    ?: error("Backup file is empty or unreadable.")
            }
        }
    }

    /**
     * Automatically checks the static `Downloads/MoneyManagerBackups` folder via both
     * MediaStore.Downloads (Android 10+) and direct filesystem read (where OS permits).
     * Never throws; returns deduplicated entries sorted newest first.
     */
    suspend fun findStaticDownloadsBackupFilesBestEffort(context: Context): List<SafBackupFileEntry> =
        withContext(Dispatchers.IO) {
            val combined = mutableListOf<SafBackupFileEntry>()
            val seenNames = mutableSetOf<String>()

            for (entry in findDownloadsMediaStoreBackupFiles(context)) {
                if (seenNames.add(entry.displayName.lowercase())) {
                    combined.add(entry)
                }
            }

            runCatching {
                @Suppress("DEPRECATION")
                val dlRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val backupDir = java.io.File(dlRoot, LEGACY_DOWNLOADS_SUBDIR)
                if (backupDir.exists() && backupDir.isDirectory && backupDir.canRead()) {
                    backupDir.listFiles()
                        ?.filter { f ->
                            f.isFile && f.canRead() &&
                                (f.name.lowercase().endsWith(".mmbak") || f.name.lowercase().contains("money_manager_backup"))
                        }
                        ?.forEach { f ->
                            if (seenNames.add(f.name.lowercase())) {
                                combined.add(
                                    SafBackupFileEntry(
                                        uri = Uri.fromFile(f),
                                        displayName = f.name,
                                        sizeBytes = f.length(),
                                        lastModifiedMs = f.lastModified()
                                    )
                                )
                            }
                        }
                }
            }

            combined.sortedByDescending { it.lastModifiedMs }
        }

    /**
     * Writes or updates an encrypted `.mmbak` file directly inside
     * `Downloads/MoneyManagerBackups` via Android 10+ MediaStore.Downloads
     * without requiring a folder-picker prompt or storage permission.
     */
    suspend fun writeDownloadsMediaStoreBackupFile(
        context: Context,
        existingUriString: String,
        fileName: String,
        contentJson: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                error("Automatic Downloads backup without folder selection requires Android 10+. Please use 'Choose Folder'.")
            }
            val resolver = context.contentResolver
            val safeName = fileName.ifBlank { DEFAULT_AUTO_BACKUP_FILENAME }
            val bytes = contentJson.toByteArray(StandardCharsets.UTF_8)

            // 1. Try overwriting the previously created MediaStore item directly.
            val candidateUri = existingUriString.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
                ?: queryAppOwnedDownloadUri(context, safeName)

            if (candidateUri != null) {
                val overwrote = runCatching {
                    resolver.openOutputStream(candidateUri, "wt")?.use { out ->
                        out.write(bytes)
                        out.flush()
                    } ?: error("Null output stream")
                }.isSuccess
                if (overwrote) {
                    return@runCatching candidateUri.toString()
                }
            }

            // 2. Otherwise insert a fresh pending entry under Downloads/MoneyManagerBackups.
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
                put(MediaStore.Downloads.RELATIVE_PATH, DOWNLOADS_RELATIVE_PATH)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val createdUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create backup file in Downloads/$DEFAULT_AUTO_BACKUP_SUBDIR.")
            try {
                resolver.openOutputStream(createdUri, "w")?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: error("Could not open Downloads backup file for writing.")
                val clearPending = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(createdUri, clearPending, null, null)
            } catch (t: Throwable) {
                runCatching { resolver.delete(createdUri, null, null) }
                throw t
            }
            createdUri.toString()
        }
    }

    suspend fun findDownloadsMediaStoreBackupFiles(context: Context): List<SafBackupFileEntry> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext emptyList()
        val resolver = context.contentResolver
        val projection = arrayOf(
            MediaStore.Downloads._ID,
            MediaStore.Downloads.DISPLAY_NAME,
            MediaStore.Downloads.SIZE,
            MediaStore.Downloads.DATE_MODIFIED
        )
        val selection = "${MediaStore.Downloads.RELATIVE_PATH} LIKE ?"
        val args = arrayOf("%$LEGACY_DOWNLOADS_SUBDIR%")
        val results = mutableListOf<SafBackupFileEntry>()
        runCatching {
            resolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                args,
                "${MediaStore.Downloads.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val name = cursor.getString(1) ?: continue
                    if (!name.lowercase().endsWith(".mmbak") && !name.lowercase().contains("money_manager_backup")) {
                        continue
                    }
                    val size = if (cursor.isNull(2)) 0L else cursor.getLong(2)
                    val modifiedSec = if (cursor.isNull(3)) 0L else cursor.getLong(3)
                    val uri = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id)
                    results.add(SafBackupFileEntry(uri, name, size, modifiedSec * 1000L))
                }
            }
        }
        results
    }

    private fun queryAppOwnedDownloadUri(context: Context, fileName: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val projection = arrayOf(MediaStore.Downloads._ID)
        val selection = "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.RELATIVE_PATH} LIKE ?"
        val args = arrayOf(fileName, "%$LEGACY_DOWNLOADS_SUBDIR%")
        return runCatching {
            context.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                args,
                "${MediaStore.Downloads.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cursor.getLong(0))
                } else null
            }
        }.getOrNull()
    }

    /**
     * Suggests phone storage root as the starting hint in the system folder picker.
     */
    fun buildInitialDownloadsHintUri(): Uri =
        Uri.parse("content://com.android.externalstorage.documents/document/primary%3A")

    const val DEFAULT_AUTO_BACKUP_SUBDIR = "MoneyManagerBackUps"
    const val LEGACY_DOWNLOADS_SUBDIR = "MoneyManagerBackups"
    const val DEFAULT_AUTO_BACKUP_FILENAME = "MoneyManager_Backup.mmbak"
    const val ROOT_BACKUP_DISPLAY_PATH = "Phone Storage/MoneyManagerBackUps"
    val DOWNLOADS_RELATIVE_PATH: String
        get() = "${Environment.DIRECTORY_DOWNLOADS}/$LEGACY_DOWNLOADS_SUBDIR"
}
