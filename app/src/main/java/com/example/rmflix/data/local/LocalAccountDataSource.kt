package com.example.rmflix.data.local

import android.annotation.SuppressLint
import android.content.SharedPreferences
import com.example.rmflix.data.model.LocalAccountDataModel
import com.example.rmflix.data.model.LocalProfileDataModel
import com.example.rmflix.di.StorageIo
import com.example.rmflix.exception.LocalStorageException
import com.example.rmflix.extensions.commitOrThrow
import java.util.UUID
import javax.crypto.SecretKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Singleton
@SuppressLint("UseKtx") // The KTX editor discards the commit result needed for rollback.
internal class LocalAccountDataSource @Inject constructor(
    private val stores: LocalPreferenceStores,
    private val cipher: AccountCipher,
    @param:StorageIo private val ioDispatcher: CoroutineDispatcher
) {
    private val lock = Mutex()
    private var accountCreationNeedsCleanup = false

    suspend fun readAccount(): LocalAccountDataModel? = access {
        if (stores.account.getBoolean(REMOVAL_PENDING, false)) {
            finishAccountRemoval()
            null
        } else {
            readStoredAccount()
        }
    }

    suspend fun readProfile(): LocalProfileDataModel = access {
        val account = requireActiveAccount()
        LocalProfileDataModel(account, stores.photos.path(account.photoFilename))
    }

    suspend fun replacePhoto(source: String): String = access {
        val account = requireActiveAccount()
        val name = stores.photos.stage(source)
        val path = try {
            stores.account.edit()
                .putString(PREVIOUS_PHOTO, account.photoFilename.orEmpty())
                .putString(PHOTO, name)
                .commitOrThrow()
            // A candidate becomes readable only after the metadata write is confirmed.
            stores.photos.publish(name)
        } catch (failure: Exception) {
            stores.photos.discardStaged(name)
            stores.account.edit()
                .putString(PHOTO, account.photoFilename)
                .remove(PREVIOUS_PHOTO)
                .commitOrThrow()
            throw failure
        }
        stores.photos.delete(account.photoFilename)
        path
    }

    suspend fun removeAccount() = access {
        // Publish the removal guard before deleting any part of the account.
        stores.account.edit().putBoolean(REMOVAL_PENDING, true).commitOrThrow()
        finishAccountRemoval()
    }

    private fun finishAccountRemoval() {
        stores.encrypted.edit().clear().commitOrThrow()
        stores.sessionReceipt.clear()
        stores.photos.clear()
        if (!stores.account.edit().clear().commit()) {
            stores.account.edit().putBoolean(REMOVAL_PENDING, true).commitOrThrow()
            throw LocalStorageException("Could not finish removing the local account.")
        }
    }

    private fun requireActiveAccount(): LocalAccountDataModel =
        readStoredAccount()?.takeIf { it.sessionActive } ?: throw unreadable()

    suspend fun createAccount(account: LocalAccountDataModel): Boolean = access {
        if (readStoredAccount() != null) return@access false

        val key = cipher.existingKey() ?: cipher.createKey()
        val encrypted = stores.encrypted.edit().clear()
            .putEncrypted(EMAIL, account.email, key)
            .putEncrypted(PASSWORD, account.password, key)
            .putEncrypted(SESSION, false.toString(), key)

        // The metadata commit publishes the account only after the encrypted values are durable.
        stores.account.edit().putBoolean(CREATION_PENDING, true).commitOrThrow()
        try {
            encrypted.commitOrThrow()
            stores.account.edit()
                .putString(NAME, account.name)
                .putString(SURNAME, account.surname)
                .putInt(AGE, account.age)
                .putString(PHOTO, account.photoFilename)
                .remove(CREATION_PENDING)
                .commitOrThrow()
        } catch (failure: LocalStorageException) {
            accountCreationNeedsCleanup = true
            finishAccountCreationRollback()
            throw failure
        }
        true
    }

    suspend fun writeSession(active: Boolean) = access {
        if (readStoredAccount() == null) throw LocalStorageException("No local account exists.")
        val key = cipher.existingKey() ?: throw unreadable()
        val previousCiphertext = stores.encrypted.getString(SESSION, null) ?: throw unreadable()
        val previousIv = stores.encrypted.getString(ivKey(SESSION), null) ?: throw unreadable()
        val wasPending = stores.account.getBoolean(SESSION_WRITE_PENDING, false)
        val receiptId = if (active) UUID.randomUUID().toString() else null
        val session = receiptId?.let { SESSION_RECEIPT_PREFIX + it } ?: false.toString()
        // Persist the guard before touching the session so an interrupted write cannot sign anyone in.
        stores.account.edit().putBoolean(SESSION_WRITE_PENDING, true).commitOrThrow()
        try {
            stores.encrypted.edit().putEncrypted(SESSION, session, key).commitOrThrow()
        } catch (failure: LocalStorageException) {
            val rolledBack = stores.encrypted.edit()
                .putString(SESSION, previousCiphertext)
                .putString(ivKey(SESSION), previousIv)
                .commit()
            if (rolledBack && !wasPending) finishSessionWrite()
            throw failure
        }
        finishSessionWrite()
        if (receiptId != null) stores.sessionReceipt.publish(receiptId)
    }

    private fun finishSessionWrite() {
        if (!stores.account.edit().remove(SESSION_WRITE_PENDING).commit()) {
            stores.account.edit().putBoolean(SESSION_WRITE_PENDING, true).commitOrThrow()
            throw LocalStorageException("Could not save the local session.")
        }
    }

    private fun finishAccountCreationRollback() {
        // Keep the draft marked until its credentials have been removed.
        stores.account.edit().putBoolean(CREATION_PENDING, true).commitOrThrow()
        stores.encrypted.edit().clear().commitOrThrow()
        stores.account.edit().clear().commitOrThrow()
        accountCreationNeedsCleanup = false
    }

    private fun readStoredAccount(): LocalAccountDataModel? {
        if (stores.account.getBoolean(REMOVAL_PENDING, false)) throw unreadable()
        if (stores.account.all.isEmpty()) return null
        val key = cipher.existingKey() ?: throw unreadable()
        val session = readEncrypted(SESSION, key)
        val active = when {
            session == "true" -> true // Sessions saved before receipts were introduced.
            session == "false" -> false
            session.startsWith(SESSION_RECEIPT_PREFIX) ->
                stores.sessionReceipt.matches(session.removePrefix(SESSION_RECEIPT_PREFIX))
            else -> throw unreadable()
        }
        return LocalAccountDataModel(
            name = stores.account.getString(NAME, null) ?: throw unreadable(),
            surname = stores.account.getString(SURNAME, null) ?: throw unreadable(),
            age = stores.account.getInt(AGE, 0).takeIf { it > 0 } ?: throw unreadable(),
            email = readEncrypted(EMAIL, key),
            password = readEncrypted(PASSWORD, key),
            photoFilename = readPhotoFilename(),
            sessionActive = active && !stores.account.getBoolean(SESSION_WRITE_PENDING, false)
        )
    }

    private fun readPhotoFilename(): String? {
        val candidate = stores.account.getString(PHOTO, null)
        val previous = stores.account.getString(PREVIOUS_PHOTO, null) ?: return candidate
        return if (stores.photos.path(candidate) != null) candidate else previous.ifEmpty { null }
    }

    private fun readEncrypted(field: String, key: SecretKey): String = cipher.decrypt(
        field,
        stores.encrypted.getString(field, null) ?: throw unreadable(),
        stores.encrypted.getString(ivKey(field), null) ?: throw unreadable(),
        key
    )

    private fun SharedPreferences.Editor.putEncrypted(field: String, value: String, key: SecretKey):
        SharedPreferences.Editor {
        val (ciphertext, iv) = cipher.encrypt(field, value, key)
        return putString(field, ciphertext).putString(ivKey(field), iv)
    }

    private suspend fun <T> access(operation: () -> T): T = withContext(ioDispatcher) {
        lock.withLock {
            try {
                if (accountCreationNeedsCleanup || stores.account.getBoolean(CREATION_PENDING, false)) {
                    finishAccountCreationRollback()
                }
                operation()
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: LocalStorageException) {
                throw failure
            } catch (failure: Exception) {
                throw unreadable()
            }
        }
    }

    private fun unreadable() = LocalStorageException("Could not read or update the local account.")
    private fun ivKey(field: String) = "${field}_iv"

    private companion object {
        const val NAME = "name"
        const val SURNAME = "surname"
        const val AGE = "age"
        const val PHOTO = "photo_filename"
        const val PREVIOUS_PHOTO = "previous_photo_filename"
        const val EMAIL = "email"
        const val PASSWORD = "password"
        const val SESSION = "session"
        const val SESSION_RECEIPT_PREFIX = "active:"
        const val SESSION_WRITE_PENDING = "session_write_pending"
        const val CREATION_PENDING = "account_creation_pending"
        const val REMOVAL_PENDING = "account_removal_pending"
    }
}
