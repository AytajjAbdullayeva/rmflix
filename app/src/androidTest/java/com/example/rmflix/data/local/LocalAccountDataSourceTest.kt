package com.example.rmflix.data.local

import android.content.ContentValues
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.example.rmflix.data.model.LocalAccountDataModel
import com.example.rmflix.data.repository.LocalAccountRepository
import com.example.rmflix.domain.interactor.CheckSessionImpl
import com.example.rmflix.domain.interactor.LogInImpl
import com.example.rmflix.domain.model.LoginResultDomainModel
import com.example.rmflix.domain.model.SessionStatusDomainModel
import com.example.rmflix.exception.LocalStorageException
import java.io.File
import java.security.KeyStore
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalAccountDataSourceTest {
    private val target = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefix = "storage_test_${UUID.randomUUID()}"
    private var failNextMetadataCommit = false
    private var failCreationRollback = false
    private var sessionCommitsToFail = 0
    private var sessionGuardCommitsToFail = 0
    private var photoCommitsToFail = 0
    private val disposablePhotos = mutableListOf<Uri>()
    private val context = object : ContextWrapper(target) {
        override fun getFilesDir() = File(target.cacheDir, prefix)
        override fun getNoBackupFilesDir() = File(filesDir, "no_backup").apply { mkdirs() }

        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
            val preferences = super.getSharedPreferences("${prefix}_$name", mode)
            return object : SharedPreferences by preferences {
                override fun edit(): SharedPreferences.Editor {
                    val editor = preferences.edit()
                    return object : SharedPreferences.Editor by editor {
                        private var publishesAccount = false
                        private var writesPhotoFilename = false
                        private var removesSessionGuard = false
                        private var restoresSessionGuard = false

                        override fun putString(key: String?, value: String?) = apply {
                            if (key == "name") publishesAccount = true
                            if (key == "photo_filename") writesPhotoFilename = true
                            editor.putString(key, value)
                        }

                        override fun putInt(key: String?, value: Int) = apply { editor.putInt(key, value) }
                        override fun putBoolean(key: String?, value: Boolean) = apply {
                            if (key == "session_write_pending" && value) restoresSessionGuard = true
                            editor.putBoolean(key, value)
                        }
                        override fun remove(key: String?) = apply {
                            if (key == "session_write_pending") removesSessionGuard = true
                            editor.remove(key)
                        }
                        override fun clear() = apply { editor.clear() }

                        override fun commit(): Boolean {
                            if (writesPhotoFilename && photoCommitsToFail > 0) {
                                // Persist the replacement reference and then fail to restore the previous one.
                                if (photoCommitsToFail == 2) check(editor.commit())
                                photoCommitsToFail--
                                return false
                            }
                            if (name == LocalPreferenceStores.ENCRYPTED_FILE && sessionCommitsToFail > 0) {
                                // Leave the attempted active value on disk and fail to restore the old one.
                                if (sessionCommitsToFail == 2) check(editor.commit())
                                sessionCommitsToFail--
                                return false
                            }
                            if (sessionGuardCommitsToFail == 2 && removesSessionGuard) {
                                check(editor.commit())
                                sessionGuardCommitsToFail--
                                return false
                            }
                            if (sessionGuardCommitsToFail == 1 && restoresSessionGuard) {
                                sessionGuardCommitsToFail--
                                return false
                            }
                            val committed = editor.commit()
                            if (publishesAccount && failNextMetadataCommit) {
                                failNextMetadataCommit = false
                                if (failCreationRollback) sessionCommitsToFail = 1
                                return false
                            }
                            return committed
                        }
                    }
                }
            }
        }
    }
    private val stores = LocalPreferenceStores(context)
    private val cipher = AccountCipher(prefix)
    private val source = LocalAccountDataSource(stores, cipher, Dispatchers.IO)
    private val dummy = LocalAccountDataModel(
        "Test", "User", 24, "dummy-storage@example.test", "  test-password  ", "dummy.jpg"
    )

    @After
    fun cleanUp() {
        deleteKey()
        context.filesDir.deleteRecursively()
        disposablePhotos.forEach { target.contentResolver.delete(it, null, null) }
        for (name in listOf(LocalPreferenceStores.ACCOUNT_FILE, LocalPreferenceStores.ENCRYPTED_FILE)) {
            target.deleteSharedPreferences("${prefix}_$name")
        }
    }

    @Test
    @SdkSuppress(minSdkVersion = 29)
    fun failedPhotoCommitAndRollbackKeepTheOriginalAcrossReopenAndRetry() = runBlocking {
        assertTrue(source.createAccount(dummy))
        source.writeSession(true)
        val original = File(source.replacePhoto(disposablePhoto(Color.BLUE).toString()))
        val originalBytes = original.readBytes()
        val replacementUri = disposablePhoto(Color.GREEN).toString()

        photoCommitsToFail = 2
        try {
            source.replacePhoto(replacementUri)
            fail("Expected the replacement filename write and rollback to fail")
        } catch (_: LocalStorageException) {
            assertEquals(0, photoCommitsToFail)
        }
        val candidate = requireNotNull(stores.account.getString("photo_filename", null))
        assertNotEquals(original.name, candidate)
        val metadata = File(
            target.applicationInfo.dataDir, "shared_prefs/${prefix}_${LocalPreferenceStores.ACCOUNT_FILE}.xml"
        )
        assertTrue(metadata.readText().contains(candidate))
        assertEquals(listOf(original.name), original.parentFile!!.list()!!.toList())

        val reopened = LocalAccountDataSource(LocalPreferenceStores(context), AccountCipher(prefix), Dispatchers.IO)
        assertEquals(original.absolutePath, reopened.readProfile().photoPath)
        assertArrayEquals(originalBytes, original.readBytes())

        val replacement = File(source.replacePhoto(replacementUri))
        assertEquals(replacement.absolutePath, reopened.readProfile().photoPath)
        assertNotEquals(original, replacement)
        assertTrue(replacement.isFile)
        assertFalse(original.exists())
    }

    @Test
    fun partialLogoutCannotRestoreAnActiveSessionAndCleanupCanResume() = runBlocking {
        assertTrue(source.createAccount(dummy))
        source.writeSession(true)
        val photo = File(context.filesDir, "profile_photos/dummy.jpg")
        assertTrue(photo.parentFile!!.mkdirs())
        photo.writeText("disposable private copy")
        sessionCommitsToFail = 1
        try {
            source.removeAccount()
            fail("Expected encrypted preference cleanup to fail")
        } catch (_: LocalStorageException) {
            assertTrue(photo.exists())
            assertTrue(stores.encrypted.contains("session"))
        }
        val reopened = LocalAccountDataSource(LocalPreferenceStores(context), AccountCipher(prefix), Dispatchers.IO)
        sessionCommitsToFail = 1
        try {
            reopened.readAccount()
            fail("Expected incomplete cleanup to block all account reads")
        } catch (_: LocalStorageException) {
            assertTrue(stores.encrypted.contains("session"))
        }
        assertNull(reopened.readAccount())
        assertFalse(photo.exists())
        assertTrue(stores.account.all.isEmpty())
        assertTrue(stores.encrypted.all.isEmpty())
    }

    @Test
    fun accountRoundTripsAndRawFilesContainOnlyEncryptedSecrets() = runBlocking {
        assertNull(source.readAccount())
        assertTrue(source.createAccount(dummy))
        assertFalse(source.createAccount(dummy))
        val reopened = LocalAccountDataSource(LocalPreferenceStores(context), AccountCipher(prefix), Dispatchers.IO)
        val saved = requireNotNull(reopened.readAccount())
        assertEquals(dummy.name, saved.name)
        assertEquals(dummy.surname, saved.surname)
        assertEquals(dummy.age, saved.age)
        assertEquals(dummy.email, saved.email)
        assertEquals(dummy.password, saved.password)
        assertEquals(dummy.photoFilename, saved.photoFilename)
        assertFalse(saved.sessionActive)
        assertNull(requireNotNull(cipher.existingKey()).encoded)

        assertEquals(setOf("email", "email_iv", "password", "password_iv", "session", "session_iv"),
            stores.encrypted.all.keys)
        assertEquals(3, listOf("email_iv", "password_iv", "session_iv")
            .map { stores.encrypted.getString(it, null) }.toSet().size)
        for (name in listOf(LocalPreferenceStores.ACCOUNT_FILE, LocalPreferenceStores.ENCRYPTED_FILE)) {
            val xml = File(target.applicationInfo.dataDir, "shared_prefs/${prefix}_$name.xml").readText()
            assertFalse(xml.contains(dummy.email))
            assertFalse(xml.contains(dummy.password.trim()))
        }
    }

    @Test
    fun repeatedSessionValueUsesFreshIv() = runBlocking {
        assertTrue(source.createAccount(dummy))
        source.writeSession(true)
        val firstIv = stores.encrypted.getString("session_iv", null)
        source.writeSession(true)
        assertNotEquals(firstIv, stores.encrypted.getString("session_iv", null))
        assertTrue(requireNotNull(source.readAccount()).sessionActive)
    }

    @Test
    fun tamperedCiphertextAndMissingKeyRejectActiveSession() = runBlocking {
        assertTrue(source.createAccount(dummy))
        source.writeSession(true)
        val original = stores.encrypted.getString("email", null)
        assertTrue(stores.encrypted.edit().putString("email", "AAAA").commit())
        assertUnreadable()
        assertTrue(stores.encrypted.edit().putString("email", original).commit())
        deleteKey()
        assertUnreadable()
    }

    @Test
    fun incompleteAccountNeverRestoresAnActiveSession() = runBlocking {
        assertTrue(source.createAccount(dummy))
        source.writeSession(true)
        assertTrue(stores.account.edit().clear().commit())
        assertNull(source.readAccount())
        assertTrue(source.createAccount(dummy))
        assertFalse(requireNotNull(source.readAccount()).sessionActive)
        assertTrue(stores.encrypted.edit().clear().commit())
        assertUnreadable()
    }

    @Test
    fun failedMetadataCommitRollsBackBothFilesAndAllowsRetry() = runBlocking {
        failNextMetadataCommit = true
        try {
            source.createAccount(dummy)
            fail("Expected a storage write error")
        } catch (_: LocalStorageException) {
            assertTrue(stores.account.all.isEmpty())
            assertTrue(stores.encrypted.all.isEmpty())
        }
        assertNull(source.readAccount())
        assertTrue(source.createAccount(dummy))
    }

    @Test
    fun failedAccountWriteAndRollbackCanRecoverOnTheSameDataSource() = runBlocking {
        failNextMetadataCommit = true
        failCreationRollback = true
        try {
            source.createAccount(dummy)
            fail("Expected the account write and rollback to fail")
        } catch (_: LocalStorageException) {
            assertEquals(0, sessionCommitsToFail)
            assertTrue(stores.account.getBoolean("account_creation_pending", false))
            assertTrue(stores.encrypted.contains("session"))
        }

        assertTrue(source.createAccount(dummy))
        assertFalse(requireNotNull(source.readAccount()).sessionActive)
        val duplicate = LocalAccountDataModel("Second", "User", 25, "second@example.test", "test-password")
        assertFalse(source.createAccount(duplicate))
        assertEquals(dummy.email, source.readAccount()?.email)
    }

    private suspend fun assertUnreadable() {
        try {
            source.readAccount()
            fail("Expected unreadable storage")
        } catch (_: LocalStorageException) {
            // The caller receives a storage error without an authenticated account.
        }
    }

    @Test
    fun failedSessionWriteAndRollbackCannotRestoreAnActiveSession() = runBlocking {
        assertTrue(source.createAccount(dummy))
        sessionCommitsToFail = 2
        try {
            source.writeSession(true)
            fail("Expected a session write error")
        } catch (_: LocalStorageException) {
            assertEquals(0, sessionCommitsToFail)
        }
        val reopened = LocalAccountDataSource(LocalPreferenceStores(context), AccountCipher(prefix), Dispatchers.IO)
        val account = requireNotNull(reopened.readAccount())
        assertFalse(account.sessionActive)
        assertEquals(dummy.email, account.email)
        sessionCommitsToFail = 1
        try {
            reopened.writeSession(true)
            fail("Expected a retry write error")
        } catch (_: LocalStorageException) {
            assertFalse(requireNotNull(reopened.readAccount()).sessionActive)
        }
        reopened.writeSession(true)
        assertTrue(requireNotNull(reopened.readAccount()).sessionActive)
    }

    @Test
    fun failedGuardRemovalAndRestorationCannotActivateThePersistedSession() = runBlocking {
        assertTrue(source.createAccount(dummy))
        sessionGuardCommitsToFail = 2

        val login = LogInImpl(LocalAccountRepository(source))
        assertEquals(LoginResultDomainModel.StorageFailure, login(dummy.email, dummy.password))
        assertEquals(0, sessionGuardCommitsToFail)
        val candidate = cipher.decrypt(
            "session",
            requireNotNull(stores.encrypted.getString("session", null)),
            requireNotNull(stores.encrypted.getString("session_iv", null)),
            requireNotNull(cipher.existingKey())
        )
        assertTrue(candidate == "true" || candidate.startsWith("active:"))
        val rawAccount = File(
            target.applicationInfo.dataDir, "shared_prefs/${prefix}_${LocalPreferenceStores.ACCOUNT_FILE}.xml"
        )
        assertFalse(rawAccount.readText().contains("session_write_pending"))

        val reopened = LocalAccountDataSource(LocalPreferenceStores(context), AccountCipher(prefix), Dispatchers.IO)
        val repository = LocalAccountRepository(reopened)
        assertEquals(SessionStatusDomainModel.Inactive, CheckSessionImpl(repository)())
        assertEquals(LoginResultDomainModel.SignedIn, LogInImpl(repository)(dummy.email, dummy.password))
        assertEquals(SessionStatusDomainModel.Active, CheckSessionImpl(repository)())
    }

    @Test
    fun sessionFromBeforeReceiptsStillRestores() = runBlocking {
        assertTrue(source.createAccount(dummy))
        val (encrypted, iv) = cipher.encrypt("session", "true", requireNotNull(cipher.existingKey()))
        assertTrue(stores.encrypted.edit().putString("session", encrypted).putString("session_iv", iv).commit())
        val reopened = LocalAccountDataSource(LocalPreferenceStores(context), AccountCipher(prefix), Dispatchers.IO)
        assertEquals(SessionStatusDomainModel.Active, CheckSessionImpl(LocalAccountRepository(reopened))())
    }

    private fun deleteKey() {
        KeyStore.getInstance("AndroidKeyStore").apply {
            load(null)
            deleteEntry(prefix)
        }
    }

    private fun disposablePhoto(color: Int): Uri {
        val resolver = target.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "${prefix}_$color.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        }
        val uri = requireNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
        disposablePhotos.add(uri)
        val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(color)
            requireNotNull(resolver.openOutputStream(uri)).use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            bitmap.recycle()
        }
        return uri
    }
}
