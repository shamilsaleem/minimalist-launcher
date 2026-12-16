package com.minimalist.launcher

import android.content.Context
import android.provider.ContactsContract

data class ContactEntry(
    val contactId: Long,
    val name: String,
    val number: String,
    val photoUri: String?
)

object ContactsRepository {
    private val avatarColors = intArrayOf(
        0xFF1565C0.toInt(),
        0xFF6A1B9A.toInt(),
        0xFFAD1457.toInt(),
        0xFF00838F.toInt(),
        0xFF2E7D32.toInt(),
        0xFFEF6C00.toInt(),
        0xFF4527A0.toInt(),
        0xFF37474F.toInt()
    )

    fun avatarColor(name: String): Int {
        var hash = 0
        for (c in name) hash = 31 * hash + c.code
        return avatarColors[Math.floorMod(hash, avatarColors.size)]
    }

    fun query(context: Context, query: String, limit: Int = 30): List<ContactEntry> {
        val result = ArrayList<ContactEntry>()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return result
        val escaped = trimmed
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ? ESCAPE '\\'"
        val sortOrder = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} COLLATE NOCASE ASC"
        val seen = HashSet<String>()
        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                arrayOf("%$escaped%"),
                sortOrder
            )?.use { cursor ->
                while (cursor.moveToNext() && result.size < limit) {
                    val contactId = cursor.getLong(0)
                    val name = cursor.getString(1)?.trim().orEmpty()
                    val number = cursor.getString(2)?.trim().orEmpty()
                    if (number.isEmpty()) continue
                    val key = "$contactId|$number"
                    if (!seen.add(key)) continue
                    val photo = cursor.getString(3)?.takeIf { it.isNotBlank() }
                    result.add(ContactEntry(contactId, name.ifEmpty { number }, number, photo))
                }
            }
        } catch (_: SecurityException) {
            result.clear()
        } catch (_: Exception) {
            result.clear()
        }
        return result
    }
}
