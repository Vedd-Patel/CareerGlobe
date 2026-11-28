package com.careerglobe.app.auth

import android.app.Activity
import android.content.Context
import com.careerglobe.app.BuildConfig
import com.careerglobe.app.data.Api
import com.careerglobe.app.data.ApiError
import com.careerglobe.app.data.Me
import com.careerglobe.app.data.TokenSource
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.OAuthProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.Json
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable data class SessionUser(val uid: String, val email: String?, val name: String?, val emailVerified: Boolean)

enum class AccountState { Unknown, SignedOut, NeedsCode, Removed, Unverified, Member, Error }

data class AccountInfo(val state: AccountState = AccountState.Unknown, val me: Me? = null, val error: String = "")

/**
 * Sign-in and "who am I to the API". Firebase when the app was built with google-services.json;
 * otherwise (local development only) a fake account the API accepts with DEV_AUTH=1.
 */
class Session(context: Context, private val api: Api) {
    private val prefs = context.getSharedPreferences("cg.session", Context.MODE_PRIVATE)
    private val firebase: FirebaseAuth? =
        if (BuildConfig.FIREBASE && FirebaseApp.getApps(context).isNotEmpty()) FirebaseAuth.getInstance() else null

    private val _user = MutableStateFlow<SessionUser?>(null)
    val user: StateFlow<SessionUser?> = _user.asStateFlow()
    private val _account = MutableStateFlow(AccountInfo())
    val account: StateFlow<AccountInfo> = _account.asStateFlow()

    /** The access ticket from step 1 of sign-up, kept until the account exists. */
    var ticket: String? = null

    val available: Boolean get() = firebase != null || BuildConfig.DEV_AUTH

    init {
        api.deviceId = prefs.getString("device", null) ?: UUID.randomUUID().toString().also { prefs.edit().putString("device", it).apply() }
        if (firebase != null) {
            api.tokenSource = TokenSource { firebase.currentUser?.getIdToken(false)?.await()?.token }
            _user.value = firebase.currentUser?.toSessionUser()
            firebase.addAuthStateListener { _user.value = it.currentUser?.toSessionUser() }
        } else {
            api.tokenSource = TokenSource {
                val u = devUser()
                if (BuildConfig.DEV_AUTH && u != null) "dev:${u.uid}:${u.email ?: ""}" else null
            }
            _user.value = if (BuildConfig.DEV_AUTH) devUser() else null
        }
    }

    private fun FirebaseUser.toSessionUser() = SessionUser(uid, email, displayName, isEmailVerified)

    private fun devUser(): SessionUser? =
        prefs.getString("dev", null)?.let { runCatching { Json.decodeFromString<SessionUser>(it) }.getOrNull() }

    private fun devSignIn(email: String) {
        val uid = email.substringBefore('@').filter { it.isLetterOrDigit() }.lowercase().ifEmpty { "me" }
        val u = SessionUser(uid, email, uid, true)
        prefs.edit().putString("dev", Json.encodeToString(SessionUser.serializer(), u)).apply()
        _user.value = u
    }

    suspend fun signInGoogle(activity: Activity) = provider(activity, "google.com", "dev.google@example.com")
    suspend fun signInApple(activity: Activity) = provider(activity, "apple.com", "dev.apple@example.com")

    private suspend fun provider(activity: Activity, id: String, devEmail: String) {
        val fb = firebase ?: return devSignIn(devEmail)
        fb.startActivityForSignInWithProvider(activity, OAuthProvider.newBuilder(id).build()).await()
    }

    suspend fun signUpEmail(email: String, password: String) {
        val fb = firebase ?: return devSignIn(email)
        fb.createUserWithEmailAndPassword(email, password).await().user?.sendEmailVerification()?.await()
    }

    suspend fun signInEmail(email: String, password: String) {
        val fb = firebase ?: return devSignIn(email)
        fb.signInWithEmailAndPassword(email, password).await()
    }

    suspend fun resendVerification() { firebase?.currentUser?.sendEmailVerification()?.await() }

    suspend fun reloadUser() {
        val u = firebase?.currentUser ?: return
        u.reload().await(); u.getIdToken(true).await()
        _user.value = u.toSessionUser()
    }

    suspend fun resetPassword(email: String) { firebase?.sendPasswordResetEmail(email)?.await() }

    fun signOut() {
        firebase?.signOut()
        prefs.edit().remove("dev").apply()
        _user.value = null
        _account.value = AccountInfo(AccountState.SignedOut)
    }

    /** Asks the API who this is and files the answer as the account state. */
    suspend fun loadMe(): AccountInfo {
        val info = try {
            AccountInfo(AccountState.Member, api.get<Me>("/v1/me"))
        } catch (e: ApiError) {
            val s = when (e.code) {
                "access_code_required" -> AccountState.NeedsCode
                "access_removed" -> AccountState.Removed
                "email_not_verified" -> AccountState.Unverified
                "unauthorized" -> AccountState.SignedOut
                else -> AccountState.Error
            }
            AccountInfo(s, null, e.message)
        } catch (e: Exception) {
            AccountInfo(AccountState.Error, null, "Something went wrong.")
        }
        _account.value = info
        return info
    }

    /** Words for a Firebase failure (the API's own errors already come with a message). */
    fun message(e: Throwable): String = when ((e as? FirebaseAuthException)?.errorCode) {
        "ERROR_INVALID_EMAIL" -> "That email address doesn't look right."
        "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL", "ERROR_USER_NOT_FOUND" -> "Email or password is wrong."
        "ERROR_EMAIL_ALREADY_IN_USE" -> "An account with this email already exists. Log in instead."
        "ERROR_WEAK_PASSWORD" -> "Choose a password of at least 8 characters."
        "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Try again in a few minutes."
        "ERROR_NETWORK_REQUEST_FAILED" -> "You're offline or the server can't be reached."
        else -> (e as? ApiError)?.message ?: "Something went wrong."
    }
}
