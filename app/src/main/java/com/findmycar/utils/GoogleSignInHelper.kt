package com.findmycar.utils

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

/**
 * Utilidad para iniciar sesión con Google mediante Android Credential Manager.
 * Obtiene automáticamente `default_web_client_id` generado por `google-services.json`.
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
     * Lanza el selector de cuentas de Google y devuelve el ID Token listo para Firebase Auth.
     */
    suspend fun requestGoogleIdToken(activity: Activity): Result<String> {
        val webClientIdRes = activity.resources.getIdentifier(
            "default_web_client_id",
            "string",
            activity.packageName
        )
        if (webClientIdRes == 0) {
            return Result.failure(
                IllegalStateException(
                    "Falta configurar Google Sign-In en Firebase (no se encontró default_web_client_id en google-services.json)."
                )
            )
        }

        val webClientId = activity.getString(webClientIdRes)
        if (webClientId.isBlank()) {
            return Result.failure(
                IllegalStateException("El Web Client ID de Google está vacío en google-services.json.")
            )
        }

        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val credentialManager = CredentialManager.create(activity)
            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential

            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
                Result.success(googleCredential.idToken)
            } else {
                Result.failure(IllegalStateException("Tipo de credencial de Google no reconocido."))
            }
        } catch (_: GetCredentialCancellationException) {
            Result.failure(IllegalStateException("Inicio de sesión con Google cancelado."))
        } catch (_: NoCredentialException) {
            Result.failure(
                IllegalStateException(
                    "No se encontró ninguna cuenta de Google disponible en el dispositivo."
                )
            )
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    e.localizedMessage ?: "No se pudo iniciar sesión con Google."
                )
            )
        }
    }
}
