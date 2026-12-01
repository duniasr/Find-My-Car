package com.findmycar.utils

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

/**
 * Resultado del intento de inicio de sesión con Google mediante Credential Manager.
 */
sealed interface GoogleSignInOutcome {
    data class IdToken(val token: String) : GoogleSignInOutcome
    data object NeedsWebOAuthFallback : GoogleSignInOutcome
    data object Cancelled : GoogleSignInOutcome
    data class Error(val message: String) : GoogleSignInOutcome
}

/**
 * Utilidad para iniciar sesión con Google mediante Android Credential Manager.
 * Usa `GetSignInWithGoogleOption` para permitir elegir o añadir una cuenta de Google
 * aunque el dispositivo no tenga ninguna configurada, con fallback automático a OAuth web.
 */
object GoogleSignInHelper {

    fun Context.findActivity(): Activity? {
        var current: Context? = this
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    /**
     * Lanza el flujo nativo «Iniciar sesión con Google» y devuelve un ID Token
     * o indica si debe abrirse el flujo web OAuth de Firebase como alternativa.
     */
    suspend fun requestGoogleSignIn(activity: Activity): GoogleSignInOutcome {
        val webClientIdRes = activity.resources.getIdentifier(
            "default_web_client_id",
            "string",
            activity.packageName
        )
        val webClientId = if (webClientIdRes != 0) activity.getString(webClientIdRes) else ""
        if (webClientId.isBlank()) {
            // Si falta el Web Client ID local, probamos el flujo OAuth web gestionado por Firebase
            return GoogleSignInOutcome.NeedsWebOAuthFallback
        }

        return try {
            val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build()

            val credentialManager = CredentialManager.create(activity)
            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential

            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
                GoogleSignInOutcome.IdToken(googleCredential.idToken)
            } else {
                GoogleSignInOutcome.NeedsWebOAuthFallback
            }
        } catch (_: GetCredentialCancellationException) {
            GoogleSignInOutcome.Cancelled
        } catch (_: NoCredentialException) {
            // Si el dispositivo/emulador no tiene cuenta ni permite añadirla vía Credential Manager,
            // abrimos el inicio de sesión de Google en navegador seguro (Firebase OAuth).
            GoogleSignInOutcome.NeedsWebOAuthFallback
        } catch (_: GetCredentialUnsupportedException) {
            GoogleSignInOutcome.NeedsWebOAuthFallback
        } catch (_: GetCredentialProviderConfigurationException) {
            GoogleSignInOutcome.NeedsWebOAuthFallback
        } catch (e: Exception) {
            GoogleSignInOutcome.Error(
                e.localizedMessage ?: "No se pudo iniciar sesión con Google."
            )
        }
    }
}
