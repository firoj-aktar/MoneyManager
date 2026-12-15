package com.moneymanager.app.core.device

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.moneymanager.app.core.domain.FriendLoanSmsFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ContactEntry(
    val id: String,
    val name: String,
    val phoneNumber: String,
    val label: String = "Mobile"
)

/**
 * 100% offline Android Contacts reader for searching and picking friends for Lent & Borrow.
 * Never caches or persists the user's contact list; queries only on demand.
 */
object ContactsReader {

    fun hasReadContactsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun searchContacts(
        context: Context,
        query: String,
        limit: Int = 150
    ): List<ContactEntry> = withContext(Dispatchers.IO) {
        if (!hasReadContactsPermission(context)) return@withContext emptyList()

        val q = query.trim().lowercase()
        val qDigits = q.filter(Char::isDigit)
        val seen = LinkedHashSet<String>()
        val results = mutableListOf<ContactEntry>()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone._ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.TYPE,
            ContactsContract.CommonDataKinds.Phone.LABEL
        )

        val sortOrder = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC"

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone._ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numberIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val typeIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.TYPE)
                val labelIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.LABEL)

                while (cursor.moveToNext() && results.size < limit) {
                    val rawId = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else results.size.toString()
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim().orEmpty() else ""
                    val rawNumber = if (numberIdx >= 0) cursor.getString(numberIdx)?.trim().orEmpty() else ""
                    if (name.isBlank() && rawNumber.isBlank()) continue

                    val normalized = FriendLoanSmsFormatter.normalizePhoneNumber(rawNumber)
                    if (normalized.isBlank()) continue

                    val matches = q.isEmpty() ||
                        name.lowercase().contains(q) ||
                        rawNumber.lowercase().contains(q) ||
                        (qDigits.isNotEmpty() && normalized.filter(Char::isDigit).contains(qDigits))
                    if (!matches) continue

                    val dedupeKey = "${name.lowercase()}|$normalized"
                    if (!seen.add(dedupeKey)) continue

                    val typeCode = if (typeIdx >= 0) cursor.getInt(typeIdx) else ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                    val customLabel = if (labelIdx >= 0) cursor.getString(labelIdx) else null
                    val label = ContactsContract.CommonDataKinds.Phone.getTypeLabel(
                        context.resources,
                        typeCode,
                        customLabel
                    )?.toString().orEmpty()

                    results.add(
                        ContactEntry(
                            id = rawId,
                            name = name.ifBlank { normalized },
                            phoneNumber = normalized,
                            label = label
                        )
                    )
                }
            }
        }
        results
    }

    /**
     * Resolves a single contact picked via [androidx.activity.result.contract.ActivityResultContracts.PickContact].
     * Works cleanly without requesting broad READ_CONTACTS when launched with the system contact picker
     * (Wait: on some Android versions picking phone number directly via PickVisual/Intent.ACTION_PICK
     * with Phone.CONTENT_TYPE guarantees temporary read access to DISPLAY_NAME and NUMBER!).
     */
    suspend fun readContactFromPhoneUri(
        context: Context,
        phoneUri: Uri
    ): ContactEntry? = withContext(Dispatchers.IO) {
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone._ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        runCatching {
            context.contentResolver.query(phoneUri, projection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone._ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val id = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else "picked"
                val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim().orEmpty() else ""
                val rawNum = if (numIdx >= 0) cursor.getString(numIdx)?.trim().orEmpty() else ""
                val normalized = FriendLoanSmsFormatter.normalizePhoneNumber(rawNum)
                if (normalized.isBlank()) return@use null
                ContactEntry(
                    id = id,
                    name = name.ifBlank { normalized },
                    phoneNumber = normalized,
                    label = "Contact"
                )
            }
        }.getOrNull()
    }
}
