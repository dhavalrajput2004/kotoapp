package com.example.data

import android.content.Context
import android.provider.ContactsContract
import com.example.model.DeviceContactEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object KotoContactsHelper {

    fun normalizePhoneDigits(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        return if (digits.length >= 6) {
            digits.takeLast(15)
        } else {
            rawPhone.trim().replace(Regex("[^a-zA-Z0-9]"), "").take(18)
        }
    }

    suspend fun readDevicePhoneContacts(context: Context): List<DeviceContactEntry> =
        withContext(Dispatchers.IO) {
            val result = LinkedHashMap<String, DeviceContactEntry>()
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            try {
                context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    projection,
                    null,
                    null,
                    "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} ASC"
                )?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY
                    )
                    val numberIdx = cursor.getColumnIndex(
                        ContactsContract.CommonDataKinds.Phone.NUMBER
                    )
                    while (cursor.moveToNext() && result.size < 60) {
                        val rawName = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                        val rawPhone = if (numberIdx >= 0) cursor.getString(numberIdx).orEmpty() else ""
                        val normalized = normalizePhoneDigits(rawPhone)
                        if (normalized.length >= 6 && !result.containsKey(normalized)) {
                            val cleanName = rawName.trim().ifBlank { rawPhone.trim() }.take(80)
                            val cleanPhone = rawPhone.trim().take(40)
                            result[normalized] = DeviceContactEntry(
                                name = cleanName,
                                phoneNumber = cleanPhone,
                                normalizedPhone = normalized
                            )
                        }
                    }
                }
            } catch (_: SecurityException) {
                // Handled gracefully when permission is not granted
            } catch (_: Exception) {
                // Ignore provider errors
            }
            result.values.toList()
        }
}
