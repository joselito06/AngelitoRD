package com.jbncode.angelitord.utils

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseUser
import com.jbncode.angelitord.R

/** false = entró con Google y no tiene contraseña. [C-11] */
fun FirebaseUser.hasPassword(): Boolean =
    providerData.any { it.providerId == EmailAuthProvider.PROVIDER_ID }

/**
 * Cliente web de Google de este proyecto de Firebase, o null si todavía no está configurado.
 * Lo genera google-services.json solo si Google está activado en Firebase Auth. Por eso se
 * busca por nombre: con R.string no compilaría el proyecto que no lo tenga.
 */
@SuppressLint("DiscouragedApi")
fun Context.googleWebClientId(): String? =
    resources.getIdentifier("default_web_client_id", "string", packageName)
        .takeIf { it != 0 }
        ?.let { getString(it) }

/**
 * Muestra el selector de cuentas de Google. [C-11]
 *
 * @param context el de la Activity.
 * @return el token para Firebase Auth, o null si la persona canceló.
 */
suspend fun requestGoogleIdToken(context: Context): Result<String?> {
    val clientId = context.googleWebClientId()
        ?: return Result.failure(Exception(context.getString(R.string.auth_google_unavailable)))
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(GetSignInWithGoogleOption.Builder(clientId).build())
        .build()

    return try {
        val credential = CredentialManager.create(context).getCredential(context, request).credential
        Result.success(GoogleIdTokenCredential.createFrom(credential.data).idToken)
    } catch (_: GetCredentialCancellationException) {
        Result.success(null)
    } catch (_: NoCredentialException) {
        Result.failure(Exception(context.getString(R.string.auth_google_no_account)))
    } catch (e: GetCredentialException) {
        Log.w("GoogleSignIn", "No se pudo iniciar sesión con Google", e)
        Result.failure(Exception(context.getString(R.string.auth_google_connection)))
    } catch (e: GoogleIdTokenParsingException) {
        Log.w("GoogleSignIn", "Respuesta de Google no válida", e)
        Result.failure(Exception(context.getString(R.string.auth_google_connection)))
    }
}
