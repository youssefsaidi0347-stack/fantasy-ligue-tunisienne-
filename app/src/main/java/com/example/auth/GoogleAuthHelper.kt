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
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface GoogleSignInResult {
    data class Success(val user: FirebaseUser) : GoogleSignInResult
    data object Cancelled : GoogleSignInResult
    data object NoCredentialsAvailable : GoogleSignInResult
    data class Error(val messageFr: String) : GoogleSignInResult
}

private const val AUTH_TAG = "Auth"

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    trySend(currentUser)
    awaitClose { removeAuthStateListener(listener) }
}

private fun resolveServerClientId(context: Context): String? {
    val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    if (resId == 0) return null
    val clientId = context.getString(resId).trim()
    return clientId.ifEmpty { null }
}

suspend fun attemptAutoSignIn(context: Context): GoogleSignInResult {
    val activity = context.findActivity() ?: return GoogleSignInResult.NoCredentialsAvailable
    val serverClientId = resolveServerClientId(context)
        ?: return GoogleSignInResult.Error(
            context.getString(R.string.auth_error_missing_config),
        )

    return try {
        val googleIdOption = GetGoogleIdOption.Builder()
            .setServerClientId(serverClientId)
            .setFilterByAuthorizedAccounts(true)
            .setAutoSelectEnabled(true)
            .build()

        // Single credential option per request for API 36 compatibility
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val credentialManager = CredentialManager.create(activity)
        val result = credentialManager.getCredential(context = activity, request = request)
        val user = signInFirebaseWithCredential(result.credential)
        if (user != null) {
            GoogleSignInResult.Success(user)
        } else {
            GoogleSignInResult.NoCredentialsAvailable
        }
    } catch (_: NoCredentialException) {
        GoogleSignInResult.NoCredentialsAvailable
    } catch (e: GetCredentialCancellationException) {
        Log.w(AUTH_TAG, "Auto sign-in cancelled by user", e)
        GoogleSignInResult.Cancelled
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialException) {
        Log.w(AUTH_TAG, "Auto sign-in skipped: ${e.type}", e)
        GoogleSignInResult.NoCredentialsAvailable
    } catch (e: Exception) {
        Log.w(AUTH_TAG, "Auto sign-in failed silently", e)
        GoogleSignInResult.NoCredentialsAvailable
    }
}

suspend fun onGoogleSignInClicked(context: Context): GoogleSignInResult {
    val activity = context.findActivity()
        ?: return GoogleSignInResult.Error("Activité Android introuvable pour ouvrir Google Sign-In.")
    val serverClientId = resolveServerClientId(context)
        ?: return GoogleSignInResult.Error(
            context.getString(R.string.auth_error_missing_config),
        )

    return try {
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = serverClientId)
            .build()

        // Single credential option per request for API 36 compatibility
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        val credentialManager = CredentialManager.create(activity)
        val result = credentialManager.getCredential(context = activity, request = request)
        val user = signInFirebaseWithCredential(result.credential)
        if (user != null) {
            GoogleSignInResult.Success(user)
        } else {
            GoogleSignInResult.Error("Jeton Google invalide. Veuillez réessayer.")
        }
    } catch (e: GetCredentialCancellationException) {
        Log.w(AUTH_TAG, "Google sign-in cancelled by user", e)
        GoogleSignInResult.Cancelled
    } catch (e: NoCredentialException) {
        Log.w(AUTH_TAG, "No Google account found on device", e)
        GoogleSignInResult.Error("Aucun compte Google disponible sur cet appareil.")
    } catch (e: CancellationException) {
        throw e
    } catch (e: GoogleIdTokenParsingException) {
        Log.e(AUTH_TAG, "Failed to parse Google ID token", e)
        GoogleSignInResult.Error("Impossible de lire le compte Google. Veuillez réessayer.")
    } catch (e: GetCredentialException) {
        Log.e(AUTH_TAG, "Credential Manager error: ${e.type}", e)
        GoogleSignInResult.Error("Connexion Google impossible (${e.localizedMessage ?: "erreur système"}).")
    } catch (e: Exception) {
        Log.e(AUTH_TAG, "Firebase Google sign-in error", e)
        GoogleSignInResult.Error("Erreur de connexion : ${e.localizedMessage ?: "réessayez plus tard"}")
    }
}

private suspend fun signInFirebaseWithCredential(credential: androidx.credentials.Credential): FirebaseUser? {
    if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
        val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
        val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
        val authResult = Firebase.auth.signInWithCredential(firebaseCredential).await()
        return authResult.user
    }
    return null
}

suspend fun signOutWithCredentialClear(context: Context) {
    withContext(NonCancellable) {
        try {
            val credentialManager = CredentialManager.create(context.applicationContext)
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(AUTH_TAG, "Could not clear credential state during sign-out", e)
        }
        try {
            Firebase.auth.signOut()
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Firebase signOut error", e)
        }
    }
}
