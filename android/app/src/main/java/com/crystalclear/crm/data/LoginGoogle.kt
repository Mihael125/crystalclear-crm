package com.crystalclear.crm.data

import android.app.Activity
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.crystalclear.crm.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await

/** Entrar con la cuenta de Google del teléfono y pasar esa sesión a Firebase. */
object LoginGoogle {
    /** Devuelve null si todo salió bien, o el mensaje de error para mostrar. */
    suspend fun entrar(activity: Activity): String? = try {
        val opcion = GetSignInWithGoogleOption.Builder(activity.getString(R.string.default_web_client_id)).build()
        val pedido = GetCredentialRequest.Builder().addCredentialOption(opcion).build()
        val credencial = CredentialManager.create(activity).getCredential(activity, pedido).credential
        if (credencial is CustomCredential && credencial.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val token = GoogleIdTokenCredential.createFrom(credencial.data).idToken
            FirebaseAuth.getInstance().signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
            null
        } else {
            "No se recibió una cuenta de Google."
        }
    } catch (e: GetCredentialCancellationException) {
        "Cancelaste el inicio de sesión."
    } catch (e: Exception) {
        e.message ?: "No se pudo entrar con Google."
    }

    suspend fun salir(activity: Activity) {
        FirebaseAuth.getInstance().signOut()
        runCatching { CredentialManager.create(activity).clearCredentialState(ClearCredentialStateRequest()) }
    }
}
