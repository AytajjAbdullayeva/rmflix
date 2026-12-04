package com.example.rmflix.presentation.profile

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.provider.MediaStore
import android.system.Os
import android.view.KeyEvent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.example.rmflix.data.local.AccountCipher
import com.example.rmflix.data.local.LocalAccountDataSource
import com.example.rmflix.data.local.LocalPreferenceStores
import com.example.rmflix.data.model.LocalAccountDataModel
import com.example.rmflix.exception.LocalStorageException
import com.example.rmflix.presentation.activity.AuthenticationActivity
import com.example.rmflix.presentation.activity.MainActivity
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfileFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    @SdkSuppress(minSdkVersion = 29)
    fun profilePhotoAndLogoutWithDisposableAccount() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val preferences = listOf(LocalPreferenceStores.ACCOUNT_FILE, LocalPreferenceStores.ENCRYPTED_FILE)
            .map { context.getSharedPreferences(it, Context.MODE_PRIVATE) }
        val photoDirectory = File(context.filesDir, "profile_photos")
        assumeTrue("Profile integration requires empty test storage",
            preferences.all { it.all.isEmpty() } && photoDirectory.listFiles().orEmpty().isEmpty())
        val storage = LocalAccountDataSource(LocalPreferenceStores(context), AccountCipher(), Dispatchers.IO)
        val originals = mutableListOf<Uri>()
        val account = LocalAccountDataModel("Jamie", "Taylor", 24, "profile@example.test", "demo-pass")
        try {
            val first = insertImage(context, Color.BLUE, originals)
            val second = insertImage(context, Color.GREEN, originals)
            val corrupt = createImageEntry(context, originals)
            requireNotNull(context.contentResolver.openOutputStream(corrupt)).use {
                it.write("nonempty corrupt photo".toByteArray())
            }
            val copy = runBlocking {
                assertTrue(storage.createAccount(account))
                storage.writeSession(true)
                val previous = storage.replacePhoto(first.toString())
                try {
                    storage.replacePhoto("content://com.example.rmflix.missing/no-image")
                    fail("Expected the copy to fail")
                } catch (_: LocalStorageException) {
                    assertEquals(previous, storage.readProfile().photoPath)
                    assertTrue(File(previous).exists())
                }
                val replacement = storage.replacePhoto(second.toString())
                assertNotEquals(previous, replacement)
                assertFalse(File(previous).exists())
                try {
                    storage.replacePhoto(corrupt.toString())
                    fail("Expected an undecodable replacement to fail")
                } catch (_: LocalStorageException) {
                    assertEquals(replacement, storage.readProfile().photoPath)
                    assertEquals(listOf(File(replacement)), photoDirectory.listFiles().orEmpty().toList())
                }
                File(replacement)
            }

            ActivityScenario.launch(MainActivity::class.java).use { main ->
                waitForTag("main-home-screen")
                compose.onNodeWithTag("main-nav-Home").assertIsSelected()
                openProfile()
                waitForTag("profile-photo-loaded")
                compose.onNodeWithText("Name: Jamie").performScrollTo().assertIsDisplayed()
                click("Show password")
                compose.onNodeWithText("Password: demo-pass").performScrollTo().assertIsDisplayed()
                compose.onNodeWithTag("main-nav-Home").performClick()
                waitForTag("main-home-screen")
                openProfile()
                waitForText("Show password")
                click("Show password")
                main.recreate()
                waitForText("Show password")
                waitForTag("profile-photo-loaded")

                click("Log out")
                waitForText("Are you sure you want to log out?")
                compose.onNodeWithText("Cancel").performClick()
                compose.onNodeWithText("Are you sure you want to log out?").assertDoesNotExist()
                runBlocking { assertTrue(requireNotNull(storage.readAccount()).sessionActive) }
                assertTrue(copy.exists())
                main.onActivity { it.onBackPressedDispatcher.onBackPressed() }
                waitForTag("main-home-screen")
                openProfile()
                waitForTag("profile-photo-loaded")
                click("Log out")
                compose.onNode(hasText("Log out") and hasAnyAncestor(isDialog())).performTouchInput { click() }
                waitForText("Registration")
                assertFalse(copy.exists())
                runBlocking { assertNull(storage.readAccount()) }
                assertTrue(preferences.all { it.all.isEmpty() })
                originals.forEach { uri ->
                    context.contentResolver.openInputStream(uri).use { assertNotNull(it) }
                }
                instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
                instrumentation.waitForIdleSync()
                instrumentation.runOnMainSync {
                    val resumed = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                    assertTrue(resumed.none { it is MainActivity })
                }
            }
            ActivityScenario.launch(AuthenticationActivity::class.java).use { waitForText("Registration") }
        } finally {
            preferences.forEach { assertTrue(it.edit().clear().commit()) }
            LocalPreferenceStores(context).sessionReceipt.clear()
            photoDirectory.deleteRecursively()
            originals.forEach { context.contentResolver.delete(it, null, null) }
        }
    }

    @Test
    fun backCannotShowHomeAfterLogoutRevokesSessionButFileCleanupFails() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val stores = LocalPreferenceStores(context)
        val photoDirectory = File(context.filesDir, "profile_photos")
        assumeTrue("Logout failure regression requires empty test storage",
            stores.account.all.isEmpty() && stores.encrypted.all.isEmpty() &&
                photoDirectory.listFiles().orEmpty().isEmpty())
        val storage = LocalAccountDataSource(stores, AccountCipher(), Dispatchers.IO)
        val ownFile = File(photoDirectory, "logout-regression.image")
        try {
            runBlocking {
                assertTrue(storage.createAccount(
                    LocalAccountDataModel("Logout", "Test", 24, "logout@example.test", "demo-pass")
                ))
                storage.writeSession(true)
            }
            assertTrue(photoDirectory.isDirectory || photoDirectory.mkdirs())
            ownFile.writeText("disposable file")
            Os.chmod(photoDirectory.path, 0b101_000_000) // Owner read and traverse, without deletion permission.

            ActivityScenario.launch(MainActivity::class.java).use {
                waitForTag("main-home-screen")
                openProfile()
                waitForText("Show password")
                click("Log out")
                compose.onNode(hasText("Log out") and hasAnyAncestor(isDialog())).performClick()
                val failure = "Could not finish logging out. Try again."
                waitForText(failure)
                assertTrue(stores.encrypted.all.isEmpty())
                assertTrue(ownFile.exists())
                compose.onNodeWithTag("main-nav-Home").assertIsNotEnabled()
                instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
                compose.waitForIdle()
                compose.onNodeWithTag("main-home-screen").assertDoesNotExist()
                compose.onNodeWithText(failure).assertIsDisplayed()

                Os.chmod(photoDirectory.path, 0b111_000_000)
                click("Log out")
                compose.onNode(hasText("Log out") and hasAnyAncestor(isDialog())).performClick()
                waitForText("Registration")
                assertFalse(ownFile.exists())
                assertTrue(stores.account.all.isEmpty())
            }
        } finally {
            if (photoDirectory.exists()) Os.chmod(photoDirectory.path, 0b111_000_000)
            ownFile.delete()
            photoDirectory.delete()
            assertTrue(stores.account.edit().clear().commit())
            assertTrue(stores.encrypted.edit().clear().commit())
            stores.sessionReceipt.clear()
        }
    }

    private fun createImageEntry(context: Context, originals: MutableList<Uri>): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "rmflix-test-${UUID.randomUUID()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        }
        return requireNotNull(context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
            .also { originals += it }
    }

    private fun insertImage(context: Context, color: Int, originals: MutableList<Uri>): Uri {
        val uri = createImageEntry(context, originals)
        val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        requireNotNull(context.contentResolver.openOutputStream(uri)).use {
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
        bitmap.recycle()
        return uri
    }

    private fun openProfile() {
        compose.onNodeWithTag("main-nav-Profile").performClick().assertIsSelected()
    }

    private fun click(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun waitForText(text: String) = waitForNode(hasText(text))

    private fun waitForTag(tag: String) = waitForNode(hasTestTag(tag))

    private fun waitForNode(matcher: androidx.compose.ui.test.SemanticsMatcher) {
        compose.waitUntil(10_000) {
            compose.onAllNodes(matcher).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
    }
}
