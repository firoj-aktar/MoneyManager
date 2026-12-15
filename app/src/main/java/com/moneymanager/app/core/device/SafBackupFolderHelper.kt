package com.moneymanager.app.core.device

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
        }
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
            context.contentResolver.openInputStream(fileUri)
                ?.bufferedReader(StandardCharsets.UTF_8)
                ?.use { it.readText() }
                ?.takeIf { it.isNotBlank() }
                ?: error("Backup file is empty or unreadable.")
        }
    }

    /**
     * Suggests the Downloads directory as the starting hint in the system folder picker.
     */
    fun buildInitialDownloadsHintUri(): Uri =
        Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADownload")
}
