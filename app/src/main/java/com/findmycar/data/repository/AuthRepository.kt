package com.findmycar.data.repository

import android.content.Context
import com.findmycar.data.model.AuthMethod
import com.findmycar.data.model.UserProfile
import com.findmycar.utils.AuthValidator
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Repositorio de autenticación y perfil de usuario respaldado por Firebase Auth
 * (correo electrónico con enlace de verificación y Google Sign-In) y Cloud Firestore.
 */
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

    /**
     * Reserva un nombre de usuario de forma atómica en la colección "usernames"
     * una vez que el usuario ya está autenticado en Firebase Auth.
     */
    private suspend fun reserveUsername(
        username: String,
        uid: String
    ) {
        val db = requireFirestore()
        val usernameRef = db.collection(USERNAMES_COLLECTION)
            .document(username)

        db.runTransaction { transaction ->
            val snapshot = transaction.get(usernameRef)

            if (snapshot.exists() && snapshot.getString("uid") != uid) {
                throw IllegalArgumentException(
                    "El nombre de usuario @$username ya está en uso."
                )
            }

            transaction.set(
                usernameRef,
                mapOf("uid" to uid)
            )
        }.await()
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

    /**
     * Registra un usuario nuevo mediante correo y contraseña, reserva el @usuario de forma
     * transaccional y envía el enlace real de verificación de Firebase.
     */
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
            reserveUsername(normalizedUsername, user.uid)
        } catch (e: Exception) {
            // Si el nombre de usuario ya estaba ocupado, borramos la cuenta recién creada
            // para que el correo electrónico no quede bloqueado.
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

    /**
     * Inicia sesión con correo electrónico y contraseña y recarga el estado de verificación.
     */
    suspend fun loginWithEmail(email: String, password: String): Pair<FirebaseUser, UserProfile?> {
        val normalizedEmail = AuthValidator.normalizeEmail(email)
        val authResult = requireAuth()
            .signInWithEmailAndPassword(normalizedEmail, password)
            .await()
        val user = authResult.user
            ?: throw IllegalStateException("No se pudo iniciar sesión.")

        user.reload().await()
        val profile = getUserProfile(user.uid)
        if (user.isEmailVerified && profile != null && !profile.isVerified) {
            val verifiedProfile = profile.copy(isVerified = true)
            saveUserProfile(verifiedProfile)
            return user to verifiedProfile
        }
        return user to profile
    }

    /**
     * Autentica al usuario mediante Google Sign-In (Credential Manager ID Token).
     */
    suspend fun signInWithGoogleIdToken(idToken: String): Pair<FirebaseUser, UserProfile?> {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val authResult = requireAuth().signInWithCredential(credential).await()
        val user = authResult.user
            ?: throw IllegalStateException("No se pudo autenticar con Google.")
        val existingProfile = getUserProfile(user.uid)
        return user to existingProfile
    }

    /**
     * Completa el registro de una cuenta verificada con Google reservando el @usuario,
     * enlazando la contraseña elegida y guardando el perfil en Firestore.
     */
    suspend fun completeGoogleRegistration(
        name: String,
        username: String,
        password: String
    ): UserProfile {
        val user = requireAuth().currentUser
            ?: throw IllegalStateException("No hay una sesión de Google activa.")
        val normalizedUsername = AuthValidator.normalizeUsername(username)

        reserveUsername(normalizedUsername, user.uid)

        val email = user.email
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

    /**
     * Recarga el usuario en Firebase Auth y comprueba si ya confirmó el enlace enviado a su correo.
     */
    suspend fun reloadAndCheckEmailVerified(): Pair<Boolean, UserProfile?> {
        val user = requireAuth().currentUser ?: return false to null
        user.reload().await()
        val verified = user.isEmailVerified
        val profile = getUserProfile(user.uid)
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
