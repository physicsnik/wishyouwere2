package com.xx.wishyouwere.auth

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.NoCredentialException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GoogleSignInTest {

    @Test
    fun testResolveSignInErrorMessageForNoCredential() {
        val msg = resolveSignInErrorMessage(NoCredentialException("No credentials available"))
        assertTrue(msg.contains("Google account", ignoreCase = true))
        assertTrue(msg.contains("Settings", ignoreCase = true))
    }

    @Test
    fun testResolveSignInErrorMessageForCancellation() {
        val msg = resolveSignInErrorMessage(GetCredentialCancellationException("User cancelled"))
        assertEquals("Sign-in was cancelled.", msg)
    }

    @Test
    fun testResolveSignInErrorMessageForCredentialException() {
        val msg = resolveSignInErrorMessage(GetCredentialUnknownException("Provider unavailable"))
        assertTrue(msg.contains("Google Sign-In could not complete"))
        assertTrue(msg.contains("Provider unavailable"))
    }

    @Test
    fun testResolveSignInErrorMessageFallback() {
        val msg = resolveSignInErrorMessage(RuntimeException(""))
        assertEquals("Sign in failed. Please try again.", msg)
    }

    @Test
    fun testFindActivityNullSafe() {
        val ctx: android.content.Context? = null
        assertNull(ctx.findActivity())
    }

    @Test
    fun testGoogleServicesConfigMatchesPackageAndOAuthClients() {
        val gsFile = File("google-services.json").takeIf { it.exists() }
            ?: File("app/google-services.json")
        assertTrue("google-services.json must exist", gsFile.exists())
        val content = gsFile.readText()
        assertTrue(content.contains("\"package_name\": \"com.xx.wishyouwere\""))
        assertTrue("Must contain Android OAuth client (type 1)", content.contains("\"client_type\": 1"))
        assertTrue("Must contain Web OAuth client (type 3)", content.contains("\"client_type\": 3"))
        assertTrue("Must contain debug SHA-1 fingerprint", content.contains("38adf4667a2bcc2a04d73d46fefcc3bfc8122e2e"))
    }

    @Test
    fun testFirestoreDatabaseIdConfigured() {
        val configFile = File("src/main/res/values/firebase_applet_config.xml").takeIf { it.exists() }
            ?: File("app/src/main/res/values/firebase_applet_config.xml")
        assertTrue("firebase_applet_config.xml must exist", configFile.exists())
        val content = configFile.readText()
        assertTrue(content.contains("name=\"firestore_database_id\""))
        assertTrue(content.contains("ai-studio-android-wishyouw-"))
    }

    @Test
    fun testNoProhibitedAuthFallbacksInMainSource() {
        val mainDir = File("src/main/java").takeIf { it.exists() }
            ?: File("app/src/main/java")
        assertTrue(mainDir.exists())
        val forbidden = listOf("signInAnonymously(", "signInWithEmailAndPassword(")
        val offenders = mutableListOf<String>()
        mainDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            val text = file.readText()
            forbidden.forEach { pattern ->
                if (text.contains(pattern)) {
                    offenders.add("${file.name}: $pattern")
                }
            }
        }
        assertTrue("Forbidden auth calls found: $offenders", offenders.isEmpty())
    }
}
