package com.example.rmflix.data.local

import android.content.Context
import java.io.File

internal class LocalPreferenceStores(context: Context) {
    val photos = ProfilePhotoFiles(context)
    val account by lazy { context.getSharedPreferences(ACCOUNT_FILE, Context.MODE_PRIVATE) }
    val encrypted by lazy { context.getSharedPreferences(ENCRYPTED_FILE, Context.MODE_PRIVATE) }
    val sessionReceipt by lazy { SessionWriteReceipt(File(context.noBackupFilesDir, "rmflix_session_receipt")) }

    companion object {
        const val ACCOUNT_FILE = "rmflix_account"
        const val ENCRYPTED_FILE = "rmflix_account_encrypted"
    }
}
