package com.swipengo.data

import android.content.Context
import android.provider.ContactsContract.CommonDataKinds.Email
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

fun emailHash(email: String): String =
    MessageDigest.getInstance("SHA-256").digest(email.trim().lowercase().toByteArray()).joinToString("") { "%02x".format(it) }

/** Hashes of the emails in the address book: names, numbers and addresses never leave the phone. */
suspend fun Context.contactEmailHashes(): List<String> = withContext(Dispatchers.IO) {
    buildSet {
        contentResolver.query(Email.CONTENT_URI, arrayOf(Email.ADDRESS), null, null, null)?.use { c ->
            while (c.moveToNext()) c.getString(0)?.takeIf { '@' in it }?.let { add(emailHash(it)) }
        }
    }.toList()
}
