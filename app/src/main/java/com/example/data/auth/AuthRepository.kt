package com.example.data.auth

import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.IOException

enum class AuthErrorType {
    WRONG_CREDENTIALS,
    USER_NOT_FOUND,
    USER_DISABLED,
    EMAIL_IN_USE,
    INVALID_EMAIL,
    WEAK_PASSWORD,
    TOO_MANY_REQUESTS,
    NETWORK_ERROR,
    EMAIL_NOT_ENABLED,
    GENERIC_FAILURE,
}

sealed interface AuthOutcome {
    data class Success(val user: FirebaseUser) : AuthOutcome
    data class VerificationSent(val email: String) : AuthOutcome
    data class PasswordResetSent(val email: String) : AuthOutcome
    data object Cancelled : AuthOutcome
    data object EmailAuthNotEnabled : AuthOutcome
    data class Error(val errorType: AuthErrorType = AuthErrorType.GENERIC_FAILURE) : AuthOutcome
}

open class AuthRepository(
    val firebaseAuth: FirebaseAuth,
) {

    fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser)
        }
        firebaseAuth.addAuthStateListener(listener)
        trySend(firebaseAuth.currentUser)
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }

    suspend fun attemptSilentGoogleSignIn(context: Context): AuthOutcome? {
        if (firebaseAuth.currentUser != null) return AuthOutcome.Success(firebaseAuth.currentUser!!)
        val activity = context.findActivity() ?: return null
        val clientId = context.getString(R.string.default_web_client_id)
        val credentialManager = CredentialManager.create(context)
        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()
        return try {
            val result = credentialManager.getCredential(activity, request)
            handleGoogleCredential(result.credential as? CustomCredential)
        } catch (_: NoCredentialException) {
            null
        } catch (_: GetCredentialCancellationException) {
            null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun signInWithGoogle(context: Context): AuthOutcome {
        val activity = context.findActivity()
            ?: return AuthOutcome.Error(AuthErrorType.GENERIC_FAILURE)
        val clientId = context.getString(R.string.default_web_client_id)
        val credentialManager = CredentialManager.create(context)
        val googleOption = GetSignInWithGoogleOption.Builder(clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleOption)
            .build()

        return try {
            val result = credentialManager.getCredential(activity, request)
            handleGoogleCredential(result.credential as? CustomCredential)
        } catch (_: GetCredentialCancellationException) {
            AuthOutcome.Cancelled
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logSanitizedError("google_sign_in", e)
            AuthOutcome.Error(mapAuthError(e))
        }
    }

    private suspend fun handleGoogleCredential(credential: CustomCredential?): AuthOutcome {
        if (credential == null || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            return AuthOutcome.Error(AuthErrorType.GENERIC_FAILURE)
        }
        return try {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            val authResult = firebaseAuth.signInWithCredential(firebaseCred).await()
            val user = authResult.user
                ?: return AuthOutcome.Error(AuthErrorType.GENERIC_FAILURE)
            AuthOutcome.Success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logSanitizedError("firebase_google_cred", e)
            AuthOutcome.Error(mapAuthError(e))
        }
    }

    open suspend fun signInWithEmail(email: String, password: String): AuthOutcome {
        return try {
            val result = firebaseAuth.signInWithEmailAndPassword(email.trim(), password).await()
            val user = result.user ?: return AuthOutcome.Error(AuthErrorType.GENERIC_FAILURE)
            AuthOutcome.Success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logSanitizedError("email_sign_in", e)
            val mapped = mapAuthError(e)
            if (mapped == AuthErrorType.EMAIL_NOT_ENABLED) {
                AuthOutcome.EmailAuthNotEnabled
            } else {
                AuthOutcome.Error(mapped)
            }
        }
    }

    open suspend fun registerWithEmail(email: String, password: String): AuthOutcome {
        return try {
            val result = firebaseAuth.createUserWithEmailAndPassword(email.trim(), password).await()
            val user = result.user ?: return AuthOutcome.Error(AuthErrorType.GENERIC_FAILURE)
            runCatching { user.sendEmailVerification().await() }
            AuthOutcome.Success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logSanitizedError("email_register", e)
            val mapped = mapAuthError(e)
            if (mapped == AuthErrorType.EMAIL_NOT_ENABLED) {
                AuthOutcome.EmailAuthNotEnabled
            } else {
                AuthOutcome.Error(mapped)
            }
        }
    }

    open suspend fun sendPasswordReset(email: String): AuthOutcome {
        return try {
            firebaseAuth.sendPasswordResetEmail(email.trim()).await()
            AuthOutcome.PasswordResetSent(email.trim())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logSanitizedError("password_reset", e)
            val mapped = mapAuthError(e)
            if (mapped == AuthErrorType.EMAIL_NOT_ENABLED) {
                AuthOutcome.EmailAuthNotEnabled
            } else {
                AuthOutcome.Error(mapped)
            }
        }
    }

    private fun logSanitizedError(action: String, error: Throwable) {
        val code = (error as? FirebaseAuthException)?.errorCode ?: error::class.java.simpleName
        Log.w("KaunasGoAuth", "Auth action=$action failed code=$code")
    }

    companion object {
        fun isEmailProviderDisabled(error: Throwable): Boolean =
            mapAuthError(error) == AuthErrorType.EMAIL_NOT_ENABLED

        fun mapAuthError(error: Throwable): AuthErrorType {
            if (error is FirebaseNetworkException || error is IOException) {
                return AuthErrorType.NETWORK_ERROR
            }
            val code = (error as? FirebaseAuthException)?.errorCode
            return when (code) {
                "ERROR_INVALID_CREDENTIAL",
                "ERROR_WRONG_PASSWORD",
                -> AuthErrorType.WRONG_CREDENTIALS
                "ERROR_USER_NOT_FOUND" -> AuthErrorType.USER_NOT_FOUND
                "ERROR_USER_DISABLED" -> AuthErrorType.USER_DISABLED
                "ERROR_EMAIL_ALREADY_IN_USE" -> AuthErrorType.EMAIL_IN_USE
                "ERROR_INVALID_EMAIL" -> AuthErrorType.INVALID_EMAIL
                "ERROR_WEAK_PASSWORD" -> AuthErrorType.WEAK_PASSWORD
                "ERROR_TOO_MANY_REQUESTS" -> AuthErrorType.TOO_MANY_REQUESTS
                "ERROR_OPERATION_NOT_ALLOWED" -> AuthErrorType.EMAIL_NOT_ENABLED
                else -> {
                    val msg = listOfNotNull(error.message, error.cause?.message).joinToString(" ").lowercase()
                    when {
                        msg.contains("operation_not_allowed") ||
                            msg.contains("operation is not allowed") ||
                            msg.contains("sign-in provider is disabled") -> AuthErrorType.EMAIL_NOT_ENABLED
                        msg.contains("invalid_credential") ||
                            msg.contains("invalid-credential") ||
                            msg.contains("wrong-password") ||
                            msg.contains("wrong_password") ||
                            msg.contains("supplied auth credential is incorrect") ||
                            msg.contains("invalid login credentials") -> AuthErrorType.WRONG_CREDENTIALS
                        msg.contains("user-not-found") ||
                            msg.contains("user_not_found") ||
                            msg.contains("no user record") -> AuthErrorType.USER_NOT_FOUND
                        msg.contains("user-disabled") ||
                            msg.contains("user_disabled") -> AuthErrorType.USER_DISABLED
                        msg.contains("email-already-in-use") ||
                            msg.contains("email_already_in_use") -> AuthErrorType.EMAIL_IN_USE
                        msg.contains("invalid-email") ||
                            msg.contains("invalid_email") ||
                            msg.contains("badly formatted") -> AuthErrorType.INVALID_EMAIL
                        msg.contains("weak-password") ||
                            msg.contains("weak_password") -> AuthErrorType.WEAK_PASSWORD
                        msg.contains("too-many-requests") ||
                            msg.contains("too_many_requests") -> AuthErrorType.TOO_MANY_REQUESTS
                        msg.contains("network") ||
                            msg.contains("timeout") ||
                            msg.contains("unable to resolve host") -> AuthErrorType.NETWORK_ERROR
                        else -> AuthErrorType.GENERIC_FAILURE
                    }
                }
            }
        }
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            firebaseAuth.signOut()
            runCatching {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            }
        }
    }
}

tailrec fun Context?.findActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
