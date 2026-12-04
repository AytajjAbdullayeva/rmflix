package com.example.rmflix.presentation.registration

import android.content.Context
import android.view.KeyEvent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.example.rmflix.data.local.AccountCipher
import com.example.rmflix.data.local.LocalAccountDataSource
import com.example.rmflix.data.local.LocalPreferenceStores
import com.example.rmflix.data.repository.LocalAccountRepository
import com.example.rmflix.domain.model.AccountCreationDomainModel
import com.example.rmflix.domain.model.NewAccountDomainModel
import com.example.rmflix.presentation.activity.AuthenticationActivity
import com.example.rmflix.presentation.activity.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RegistrationFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun registrationShowsFieldErrorsThenSavesAnInactiveAccountAndOpensLogin() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val files = listOf(LocalPreferenceStores.ACCOUNT_FILE, LocalPreferenceStores.ENCRYPTED_FILE)
        assumeTrue("Registration integration requires an empty test account",
            files.all { context.getSharedPreferences(it, Context.MODE_PRIVATE).all.isEmpty() })
        val storage = LocalAccountDataSource(LocalPreferenceStores(context), AccountCipher(), Dispatchers.IO)
        val password = "  demo-pass  "
        try {
            ActivityScenario.launch(AuthenticationActivity::class.java).use {
                submit()
                listOf(
                    "Enter your name.", "Enter your surname.", "Enter a valid age in years.",
                    "Enter a valid email address.", "Enter at least 8 characters."
                ).forEach { compose.onNodeWithText(it).performScrollTo().assertIsDisplayed() }
                input(RegistrationField.Name, " Jamie ")
                input(RegistrationField.Surname, " Taylor ")
                input(RegistrationField.Age, "24")
                input(RegistrationField.Email, " demo-registration@example.test ")
                input(RegistrationField.Password, password)
                submit()
                waitForText("Login")
                compose.onNodeWithText("Create an account").performScrollTo().performClick()
                waitForText("Registration")
                input(RegistrationField.Name, "Other")
                input(RegistrationField.Surname, "User")
                input(RegistrationField.Age, "25")
                input(RegistrationField.Email, "other@example.test")
                input(RegistrationField.Password, "test-pass")
                submit()
                waitForText("An account already exists on this device. Log in.", scroll = true)
                compose.onNodeWithTag("registration-open-login").performScrollTo().performClick()
                waitForText("Login")
                compose.onNodeWithText("Registration").assertDoesNotExist()
            }
            runBlocking {
                val saved = requireNotNull(storage.readAccount())
                assertEquals("Jamie", saved.name)
                assertEquals("Taylor", saved.surname)
                assertEquals(24, saved.age)
                assertEquals("demo-registration@example.test", saved.email)
                assertEquals(password, saved.password)
                assertFalse(saved.sessionActive)
            }
        } finally {
            clearTestAccount(context, files)
        }
    }

    @Test
    fun persistedAccountOverridesSavedInitialRegistrationOnRecreation() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val files = listOf(LocalPreferenceStores.ACCOUNT_FILE, LocalPreferenceStores.ENCRYPTED_FILE)
        assumeTrue("Recreation test requires an empty test account",
            files.all { context.getSharedPreferences(it, Context.MODE_PRIVATE).all.isEmpty() })
        val storage = LocalAccountDataSource(LocalPreferenceStores(context), AccountCipher(), Dispatchers.IO)
        try {
            ActivityScenario.launch(AuthenticationActivity::class.java).use { scenario ->
                waitForText("Registration")
                // Persist without delivering the screen's success effect.
                runBlocking {
                    assertEquals(
                        AccountCreationDomainModel.Saved,
                        LocalAccountRepository(storage).createAccount(
                            NewAccountDomainModel("Recreation", "Test", 24, "restore@example.test", "test-pass")
                        )
                    )
                    assertFalse(requireNotNull(storage.readAccount()).sessionActive)
                }
                compose.onNodeWithText("Registration").assertIsDisplayed()
                scenario.recreate()
                waitForText("Login")
                compose.onNodeWithText("Registration").assertDoesNotExist()
            }
        } finally {
            clearTestAccount(context, files)
        }
    }

    @Test
    fun inactiveAccountRelaunchesToLoginAndActiveSessionRelaunchesToHome() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val files = listOf(LocalPreferenceStores.ACCOUNT_FILE, LocalPreferenceStores.ENCRYPTED_FILE)
        assumeTrue("Authentication integration requires an empty test account",
            files.all { context.getSharedPreferences(it, Context.MODE_PRIVATE).all.isEmpty() })
        val stores = LocalPreferenceStores(context)
        val storage = LocalAccountDataSource(stores, AccountCipher(), Dispatchers.IO)
        val email = "dummy-login@example.test"
        val password = "  demo-pass  "

        try {
            ActivityScenario.launch(AuthenticationActivity::class.java).use {
                input(RegistrationField.Name, "Jamie")
                input(RegistrationField.Surname, "Taylor")
                input(RegistrationField.Age, "24")
                input(RegistrationField.Email, email)
                input(RegistrationField.Password, password)
                submit()
                waitForText("Login")
            }
            runBlocking {
                val account = requireNotNull(storage.readAccount())
                assertEquals(email, account.email)
                assertFalse(account.sessionActive)
            }

            ActivityScenario.launch(AuthenticationActivity::class.java).use { scenario ->
                waitForText("Login")
                compose.onNodeWithText("Create an account").performScrollTo().performClick()
                waitForText("Registration")
                scenario.recreate()
                waitForText("Registration")
                scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
                waitForText("Login")

                submitLogin()
                waitForText("Enter a valid email address.", scroll = true)
                waitForText("Enter your password.", scroll = true)
                compose.onNodeWithTag("login-email").performTextInput(" $email ")
                val passwordField = compose.onNodeWithTag("login-password")
                passwordField.performTextInput(password.trim())
                submitLogin()
                waitForText("Email or password is incorrect.", scroll = true)
                runBlocking { assertFalse(requireNotNull(storage.readAccount()).sessionActive) }
                passwordField.performTextClearance()
                passwordField.performTextInput(password)
                submitLogin()
                waitForHome()
                runBlocking { assertTrue(requireNotNull(storage.readAccount()).sessionActive) }

                instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
                instrumentation.waitForIdleSync()
                instrumentation.runOnMainSync {
                    val resumed = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                    assertTrue(resumed.none { it is AuthenticationActivity })
                }
            }

            ActivityScenario.launch(AuthenticationActivity::class.java).use {
                waitForHome()
            }
            ActivityScenario.launch(MainActivity::class.java).use { main ->
                waitForHome()
                main.recreate()
                waitForHome()
                assertTrue(stores.encrypted.edit().clear().commit())
                main.recreate()
                waitForText("Could not read your local account.")
            }
        } finally {
            clearTestAccount(context, files)
        }
    }

    private fun waitForText(text: String, scroll: Boolean = false) {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
        val node = compose.onNodeWithText(text)
        if (scroll) node.performScrollTo()
        node.assertIsDisplayed()
    }

    private fun waitForHome() {
        compose.waitUntil(10_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("main-home-screen"))
                .fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
        compose.onNodeWithTag("main-home-screen").assertIsDisplayed()
    }

    private fun clearTestAccount(context: Context, files: List<String>) {
        for (file in files) {
            assertTrue(context.getSharedPreferences(file, Context.MODE_PRIVATE).edit().clear().commit())
        }
        LocalPreferenceStores(context).sessionReceipt.clear()
    }

    private fun submitLogin() {
        compose.onNodeWithText("Log in").performScrollTo().performClick()
    }

    private fun submit() {
        compose.onNodeWithText("Register").performScrollTo().performClick()
    }

    private fun input(field: RegistrationField, value: String) {
        compose.onNodeWithTag("registration-${field.name}").performScrollTo().performTextInput(value)
    }
}
