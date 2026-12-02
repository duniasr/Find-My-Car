package com.findmycar.data.repository

import android.app.Activity
import android.content.Context
import com.findmycar.data.model.AuthMethod
import com.findmycar.data.model.UserProfile
import com.findmycar.utils.AuthValidator
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class AuthRepository(private val appContext: Context) {

    companion object {
        private const val USERS_COLLECTION = "users"
        private const val USERNAMES_COLLECTION = "usernames"
    }

    fun isFirebaseConfigured(): Boolean = FirebaseApp.getApps(appContext).isNotEmpty()

    private fun requireAuth(): FirebaseAuth {
        check(isFirebaseConfigured()) {
            "Firebase no está configurado todavía. Añade tu archivo google-services.json en la carpeta app/."
        }
        return FirebaseAuth.getInstance()
    }

    private fun requireFirestore(): FirebaseFirestore {
        check(isFirebaseConfigured()) {
            "Firebase no está configurado todavía. Añade tu archivo google-services.json en la carpeta app/."
        }
        return FirebaseFirestore.getInstance()
    }

    fun getCurrentUser(): FirebaseUser? {
        if (!isFirebaseConfigured()) return null
        return FirebaseAuth.getInstance().currentUser
    }

    fun observeAuthUser(): Flow<FirebaseUser?> = callbackFlow {
        if (!isFirebaseConfigured()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val auth = FirebaseAuth.getInstance()
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    private suspend fun reserveUsername(
        username: String,
        uid: String,
        email: String?
    ) {
        val db = requireFirestore()
        val usernameRef = db.collection(USERNAMES_COLLECTION)
            .document(username)

        val payload = buildMap<String, Any> {
            put("uid", uid)
            if (!email.isNullOrBlank()) {
                put("email", AuthValidator.normalizeEmail(email))
            }
        }

        db.runTransaction { transaction ->
            val snapshot = transaction.get(usernameRef)

            if (snapshot.exists() && snapshot.getString("uid") != uid) {
                throw IllegalArgumentException(
                    "El nombre de usuario @$username ya está en uso."
                )
            }

            transaction.set(usernameRef, payload)
        }.await()
    }

    private suspend fun syncUsernameEmailIfNeeded(profile: UserProfile) {
        val username = profile.username
        val email = profile.email
        if (username.isBlank() || email.isNullOrBlank()) return
        val normalizedEmail = AuthValidator.normalizeEmail(email)
        runCatching {
            val usernameRef = requireFirestore()
                .collection(USERNAMES_COLLECTION)
                .document(username)
            val snapshot = usernameRef.get().await()
            if (!snapshot.exists()) {
                usernameRef.set(mapOf("uid" to profile.uid, "email" to normalizedEmail)).await()
            } else if (snapshot.getString("email").isNullOrBlank()) {
                usernameRef.update("email", normalizedEmail).await()
            }
        }
    }

    suspend fun getUserProfile(uid: String): UserProfile? {
        val doc = requireFirestore()
            .collection(USERS_COLLECTION)
            .document(uid)
            .get()
            .await()
        return if (doc.exists()) doc.toObject(UserProfile::class.java) else null
    }

    private suspend fun saveUserProfile(profile: UserProfile) {
        requireFirestore()
            .collection(USERS_COLLECTION)
            .document(profile.uid)
            .set(profile)
            .await()
    }

    private suspend fun updateFirebaseDisplayName(user: FirebaseUser, name: String) {
        val request = userProfileChangeRequest {
            displayName = name.trim()
        }
        user.updateProfile(request).await()
    }

    suspend fun registerWithEmail(
        email: String,
        password: String,
        name: String,
        username: String
    ): UserProfile {
        val normalizedEmail = AuthValidator.normalizeEmail(email)
        val normalizedUsername = AuthValidator.normalizeUsername(username)

        val authResult = requireAuth()
            .createUserWithEmailAndPassword(normalizedEmail, password)
            .await()
        val user = authResult.user
            ?: throw IllegalStateException("No se pudo crear la cuenta en Firebase.")

        try {
            reserveUsername(normalizedUsername, user.uid, normalizedEmail)
        } catch (e: Exception) {
            runCatching { user.delete().await() }
            throw e
        }

        updateFirebaseDisplayName(user, name)

        val profile = UserProfile(
            uid = user.uid,
            name = name.trim(),
            username = normalizedUsername,
            email = normalizedEmail,
            authMethod = AuthMethod.EMAIL.name,
            isVerified = false
        )
        saveUserProfile(profile)

        user.sendEmailVerification().await()
        return profile
    }

    suspend fun loginWithEmail(email: String, password: String): Pair<FirebaseUser, UserProfile?> {
        val normalizedEmail = AuthValidator.normalizeEmail(email)
        val authResult = requireAuth()
            .signInWithEmailAndPassword(normalizedEmail, password)
            .await()
        val user = authResult.user
            ?: throw IllegalStateException("No se pudo iniciar sesión.")

        user.reload().await()
        val profile = getUserProfile(user.uid)
        if (profile != null) {
            syncUsernameEmailIfNeeded(profile)
        }
        if (user.isEmailVerified && profile != null && !profile.isVerified) {
            val verifiedProfile = profile.copy(isVerified = true)
            saveUserProfile(verifiedProfile)
            return user to verifiedProfile
        }
        return user to profile
    }

    suspend fun loginWithUsername(username: String, password: String): Pair<FirebaseUser, UserProfile?> {
        val normalizedUsername = AuthValidator.normalizeUsername(username)
        val doc = requireFirestore()
            .collection(USERNAMES_COLLECTION)
            .document(normalizedUsername)
            .get()
            .await()

        if (!doc.exists()) {
            throw IllegalArgumentException("No existe ninguna cuenta con el nombre de usuario @$normalizedUsername.")
        }

        val resolvedEmail = doc.getString("email")
        if (resolvedEmail.isNullOrBlank()) {
            throw IllegalStateException(
                "Inicia sesión una vez con tu correo electrónico para activar el acceso con @$normalizedUsername."
            )
        }

        return loginWithEmail(resolvedEmail, password)
    }
    suspend fun signInWithGoogleIdToken(idToken: String): Pair<FirebaseUser, UserProfile?> {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val authResult = requireAuth().signInWithCredential(credential).await()
        val user = authResult.user
            ?: throw IllegalStateException("No se pudo autenticar con Google.")
        val existingProfile = getUserProfile(user.uid)
        if (existingProfile != null) {
            syncUsernameEmailIfNeeded(existingProfile)
        }
        return user to existingProfile
    }

    suspend fun signInWithGoogleWebFallback(activity: Activity): Pair<FirebaseUser, UserProfile?> {
        val provider = OAuthProvider.newBuilder("google.com")
            .addCustomParameter("prompt", "select_account")
            .build()
        val authResult = requireAuth()
            .startActivityForSignInWithProvider(activity, provider)
            .await()
        val user = authResult.user
            ?: throw IllegalStateException("No se pudo autenticar con Google.")
        val existingProfile = getUserProfile(user.uid)
        if (existingProfile != null) {
            syncUsernameEmailIfNeeded(existingProfile)
        }
        return user to existingProfile
    }

    suspend fun completeGoogleRegistration(
        name: String,
        username: String,
        password: String
    ): UserProfile {
        val user = requireAuth().currentUser
            ?: throw IllegalStateException("No hay una sesión de Google activa.")
        val normalizedUsername = AuthValidator.normalizeUsername(username)

        val email = user.email
        reserveUsername(normalizedUsername, user.uid, email)

        val hasPasswordProvider = user.providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID }
        if (!email.isNullOrBlank() && !hasPasswordProvider) {
            val emailCredential = EmailAuthProvider.getCredential(email, password)
            try {
                user.linkWithCredential(emailCredential).await()
            } catch (_: Exception) {
            }
        }

        updateFirebaseDisplayName(user, name)

        val profile = UserProfile(
            uid = user.uid,
            name = name.trim(),
            username = normalizedUsername,
            email = email,
            authMethod = AuthMethod.GOOGLE.name,
            isVerified = true
        )
        saveUserProfile(profile)
        return profile
    }

    suspend fun resendEmailVerification() {
        val user = requireAuth().currentUser
            ?: throw IllegalStateException("No hay ningún usuario pendiente de verificación.")
        user.sendEmailVerification().await()
    }

    suspend fun reloadAndCheckEmailVerified(): Pair<Boolean, UserProfile?> {
        val user = requireAuth().currentUser ?: return false to null
        user.reload().await()
        val verified = user.isEmailVerified
        val profile = getUserProfile(user.uid)
        if (profile != null) {
            syncUsernameEmailIfNeeded(profile)
        }
        if (verified && profile != null) {
            val updated = if (profile.isVerified) profile else profile.copy(isVerified = true).also {
                saveUserProfile(it)
            }
            return true to updated
        }
        return verified to profile
    }

    suspend fun sendPasswordResetEmail(email: String) {
        val normalizedEmail = AuthValidator.normalizeEmail(email)
        requireAuth().sendPasswordResetEmail(normalizedEmail).await()
    }

    suspend fun updateCurrentUserProfile(name: String): UserProfile {
        val user = requireAuth().currentUser
            ?: throw IllegalStateException("No hay una sesión activa.")
        val current = getUserProfile(user.uid)
            ?: UserProfile(uid = user.uid, email = user.email)

        updateFirebaseDisplayName(user, name)

        val updated = current.copy(name = name.trim())
        saveUserProfile(updated)
        return updated
    }

    fun signOut() {
        if (isFirebaseConfigured()) {
            FirebaseAuth.getInstance().signOut()
        }
    }
}
