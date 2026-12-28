package com.example.service

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.example.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.example.data.repository.CloudAccount
import kotlinx.coroutines.CancellationException
import androidx.credentials.exceptions.GetCredentialCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

/**
 * Authentication manager for Google Sign-In and Firebase Authentication state.
 *
 * Implements Android Jetpack [CredentialManager] using [GetSignInWithGoogleOption] to request
 * identity tokens from Google Play Services, exchanging them for Firebase Auth credentials.
 * Manages reactive [currentUser] authentication state flows across the application.
 *
 * @param context Application context used for initialization.
 */
class AuthManager(private val context: Context) {

    private val auth: FirebaseAuth by lazy {
        FirebaseAuth.getInstance()
    }

    private val _currentUser = MutableStateFlow<FirebaseUser?>(null)

    /** Reactive stream of the currently authenticated [FirebaseUser], or `null` if signed out. */
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _account = MutableStateFlow<CloudAccount?>(null)
    internal val account = _account.asStateFlow()
    private var listener: FirebaseAuth.AuthStateListener? = null

    private fun publish(user: FirebaseUser?) {
        if (_account.value?.uid != user?.uid) _account.value = user?.let { CloudAccount(it.uid) }
        _currentUser.value = user
    }

    fun close() {
        listener?.let { auth.removeAuthStateListener(it) }
        listener = null
        publish(null)
    }

    init {
        try {
            publish(auth.currentUser)
            val observer = FirebaseAuth.AuthStateListener { firebaseAuth ->
                if (listener != null) publish(firebaseAuth.currentUser)
            }
            listener = observer
            auth.addAuthStateListener(observer)
        } catch (e: Exception) {
            Log.w("AuthManager", "Firebase Auth init failed", e)
        }
    }

    /**
     * Initiates an interactive Google Sign-In flow via Android [CredentialManager] and authenticates with Firebase.
     *
     * @param activityContext Foreground Activity context required to anchor the credential picker sheet.
     * @return [Result] containing the signed-in [FirebaseUser] on success, or the thrown exception on failure.
     */
    suspend fun signInWithGoogle(activityContext: Context): Result<FirebaseUser> {
        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val serverClientId = activityContext.getString(R.string.default_web_client_id)

            val googleIdOption = GetSignInWithGoogleOption.Builder(serverClientId)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(activityContext, request)
            val credential = result.credential

            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val idToken = googleIdTokenCredential.idToken

            val authCredential = GoogleAuthProvider.getCredential(idToken, null)
            val authResult = auth.signInWithCredential(authCredential).await()
            val user = authResult.user ?: throw IllegalStateException("Signed in user is null")
            Result.success(user)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (cancelled: GetCredentialCancellationException) {
            Result.failure(cancelled)
        } catch (e: Exception) {
            Log.e("AuthManager", "Sign-in with Google failed", e)
            Result.failure(e)
        }
    }

    /**
     * Signs the current user out of Firebase Authentication and clears cached credentials in [CredentialManager].
     *
     * @param activityContext Context used to access the platform [CredentialManager].
     * @return [Result] indicating success or containing any exception encountered during sign-out.
     */
    suspend fun signOut(activityContext: Context): Result<Unit> {
        return try {
            auth.signOut()
            publish(null)
            val credentialManager = CredentialManager.create(activityContext)
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
            Result.success(Unit)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Log.e("AuthManager", "Sign-out failed", e)
            Result.failure(e)
        }
    }
}
