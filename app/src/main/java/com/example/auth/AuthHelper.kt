package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun resolveWebClientId(context: Context): String? =
    try {
        context.getString(R.string.default_web_client_id).takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }

private suspend fun exchangeGoogleTokenWithFirebase(idToken: String) {
    val authCredential = GoogleAuthProvider.getCredential(idToken, null)
    Firebase.auth.signInWithCredential(authCredential).await()
}

private fun describeAuthError(error: Exception): String {
    val raw = error.message.orEmpty().lowercase()
    return when {
        error is NoCredentialException ->
            "No Google account found on this device. Please sign in to a Google account in device Settings > Accounts, then tap Retry."
        error is GetCredentialInterruptedException ->
            "Sign-in was interrupted. Please tap Continue with Google again."
        error is GetCredentialProviderConfigurationException ->
            "Google Play Services Credential Provider is unavailable or outdated on this device. Update Google Play Services and retry."
        error is GetCredentialUnsupportedException ->
            "This device does not support Credential Manager sign-in. Update Google Play Services and retry."
        error is FirebaseNetworkException || "network" in raw ->
            "Internet connection issue while signing in. Check your network and retry."
        "28444" in raw || "developer console" in raw || "developer_error" in raw || "10:" in raw ->
            "Google Sign-In OAuth mismatch detected (error code 10/28444). Verify package name and SHA-1 in Firebase Console."
        error is FirebaseAuthException ->
            "Firebase Auth error (${error.errorCode}): ${error.localizedMessage ?: "Sign-in rejected."}"
        error is GetCredentialException ->
            error.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Google Sign-In failed (${error.type}). Please tap Reset & Retry."
        else ->
            error.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Sign-in failed (${error.javaClass.simpleName}). Please tap Reset & Retry."
    }
}

/**
 * Silent Google auto sign-in on startup.
 * Returns the launched [Job] so interactive sign-in can cancel it cleanly and avoid
 * overlapping Credential Manager requests.
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
): Job? {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return null
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return null
    }
    val clientId = resolveWebClientId(context) ?: run {
        Log.w("Auth", "default_web_client_id missing during auto sign-in")
        onUnauthenticated()
        return null
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    return scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                exchangeGoogleTokenWithFirebase(token)
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d("Auth", "Silent auto sign-in skipped: ${e.javaClass.simpleName}: ${e.message}")
            onUnauthenticated()
        }
    }
}

/**
 * Interactive Google / Gmail sign-in via Jetpack Credential Manager.
 * Keeps strictly ONE option per GetCredentialRequest (API 36 safe), cancels any
 * pending auto-sign-in job, and falls back to GetGoogleIdOption(filterByAuthorizedAccounts = false)
 * if GetSignInWithGoogleOption throws a recoverable credential error.
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
    clearCacheFirst: Boolean = false,
    pendingAutoSignInJob: Job? = null
) {
    pendingAutoSignInJob?.cancel()

    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context.")
        return
    }
    val clientId = resolveWebClientId(context) ?: run {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found.")
        return
    }

    scope.launch {
        try {
            if (clearCacheFirst) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("Auth", "clearCredentialState skipped: ${e.message}")
                }
            }

            // Attempt 1: Primary interactive Google Sign-In sheet (one option per request)
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
            val primaryRequest = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()

            val credential = try {
                credentialManager.getCredential(activity, primaryRequest).credential
            } catch (e: GetCredentialCancellationException) {
                throw e
            } catch (e: CancellationException) {
                throw e
            } catch (primaryError: Exception) {
                if (primaryError is FirebaseNetworkException) throw primaryError
                Log.w(
                    "Auth",
                    "Primary GetSignInWithGoogleOption failed (${primaryError.javaClass.simpleName}: ${primaryError.message}), trying Google ID picker fallback"
                )
                // Attempt 2: Separate request with all Google accounts (still one option per request)
                val fallbackOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(clientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackOption)
                    .build()
                credentialManager.getCredential(activity, fallbackRequest).credential
            }

            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                exchangeGoogleTokenWithFirebase(token)
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type returned by Google Sign-In. Please tap Reset & Retry.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            // Rethrow so LeftCompositionCancellationException on AuthScreen unmount never logs as failure
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(describeAuthError(e))
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
