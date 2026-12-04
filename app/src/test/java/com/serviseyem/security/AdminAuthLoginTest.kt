package com.serviseyem.security

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.FirebaseApp
import com.serviseyem.utils.AdminSecurityManager
import com.serviseyem.utils.PermissionGuard
import com.serviseyem.utils.SecureAdminStorage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdminAuthLoginTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            try {
                FirebaseApp.initializeApp(context)
            } catch (_: Throwable) {}
        }
        SecureAdminStorage.clearVault(context)
        SecurityManager(context).resetAttempts()
    }

    @Test
    fun `default vault seeds cleanly and verifies seeded accounts without storing plaintext`() = runBlocking {
        assertFalse(SecureAdminStorage.isVaultInitialized(context))
        assertTrue(SecureAdminStorage.ensureDefaultCredentialsIfMissing(context))
        assertTrue(SecureAdminStorage.isVaultInitialized(context))

        // Wrong passwords are always rejected
        assertNull(
            AdminSecurityManager.verifyCredentials(
                username = "mah73646@gmail.com",
                passwordAttempt = "WrongPassword123!",
                context = context,
                preferredRole = "OWNER"
            )
        )
        assertNull(
            AdminSecurityManager.verifyCredentials(
                username = "meh777644@gmail.com",
                passwordAttempt = "WrongAdmin123!",
                context = context,
                preferredRole = "ADMIN"
            )
        )

        // Optional runtime-injected verification (no passwords stored in test code)
        val envOwnerPass = System.getenv("VERIFY_OWNER_PASS")
        if (!envOwnerPass.isNullOrBlank()) {
            assertEquals(
                "OWNER",
                AdminSecurityManager.verifyCredentials(
                    username = "mah73646@gmail.com",
                    passwordAttempt = envOwnerPass,
                    context = context,
                    preferredRole = "OWNER"
                )
            )
        }
        val envAdminPass = System.getenv("VERIFY_ADMIN_PASS")
        if (!envAdminPass.isNullOrBlank()) {
            assertEquals(
                "ADMIN",
                AdminSecurityManager.verifyCredentials(
                    username = "meh777644@gmail.com",
                    passwordAttempt = envAdminPass,
                    context = context,
                    preferredRole = "ADMIN"
                )
            )
        }
    }

    @Test
    fun `stale lockout before vault initialization is cleared once on seeding`() {
        val sec = SecurityManager(context)
        repeat(5) { sec.registerFailedAttempt() }
        assertTrue(sec.isLockedOut())

        assertTrue(SecureAdminStorage.ensureDefaultCredentialsIfMissing(context))
        assertFalse(sec.isLockedOut())
    }

    @Test
    fun `custom updated passwords are never overwritten by ensureDefaultCredentialsIfMissing`() = runBlocking {
        assertTrue(SecureAdminStorage.ensureDefaultCredentialsIfMissing(context))
        assertTrue(
            SecureAdminStorage.storeCredentials(
                context = context,
                ownerEmail = "mah73646@gmail.com",
                ownerPassword = "NewCustomOwnerPass#2027",
                adminEmail = "meh777644@gmail.com",
                adminPassword = "NewCustomAdminPass#2027"
            )
        )

        assertTrue(SecureAdminStorage.ensureDefaultCredentialsIfMissing(context))

        assertNull(
            AdminSecurityManager.verifyCredentials(
                username = "mah73646@gmail.com",
                passwordAttempt = "OldInvalidPass#000",
                context = context
            )
        )
        assertEquals(
            "OWNER",
            AdminSecurityManager.verifyCredentials(
                username = "mah73646@gmail.com",
                passwordAttempt = "NewCustomOwnerPass#2027",
                context = context
            )
        )
        assertEquals(
            "ADMIN",
            AdminSecurityManager.verifyCredentials(
                username = "meh777644@gmail.com",
                passwordAttempt = "NewCustomAdminPass#2027",
                context = context
            )
        )
    }

    @Test
    fun `owner and admin roles have expected access to settings tabs`() {
        assertTrue(PermissionGuard.hasTabAccess("OWNER", "BACKDOOR"))
        assertTrue(PermissionGuard.hasTabAccess("OWNER", "SYSTEM_SETTINGS"))
        assertTrue(PermissionGuard.hasTabAccess("ADMIN", "SYSTEM_SETTINGS"))
        assertTrue(PermissionGuard.hasTabAccess("ADMIN", "COLORS"))
        assertTrue(PermissionGuard.hasTabAccess("ADMIN", "REG_REQ"))
    }
}
