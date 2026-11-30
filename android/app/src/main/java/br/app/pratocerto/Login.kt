package br.app.pratocerto

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

/**
 * Login com a conta Google. O servidor usa o ID token para identificar o usuário
 * e controlar o limite diário de fotos. O token vale ~1 h, então guardamos por 50 min.
 */
class Login(private val clientId: String) {
    private var token: String? = null
    private var validoAte = 0L

    suspend fun token(activityContext: Context): String {
        val atual = token
        if (atual != null && System.currentTimeMillis() < validoAte) return atual
        if (clientId.isBlank()) throw br.app.pratocerto.api.ErroApi("A análise por foto ainda não está ativada nesta versão de teste. Você pode adicionar os alimentos à mão.")

        val gerenciador = CredentialManager.create(activityContext)
        val credencial = try {
            pedir(gerenciador, activityContext, somenteContasJaUsadas = true)
        } catch (e: Exception) {
            pedir(gerenciador, activityContext, somenteContasJaUsadas = false)
        }
        if (credencial !is CustomCredential || credencial.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            error("Login não retornou uma conta Google.")
        }
        val novo = GoogleIdTokenCredential.createFrom(credencial.data).idToken
        token = novo
        validoAte = System.currentTimeMillis() + 50 * 60 * 1000
        return novo
    }

    fun esquecer() {
        token = null
        validoAte = 0
    }

    private suspend fun pedir(g: CredentialManager, ctx: Context, somenteContasJaUsadas: Boolean) =
        g.getCredential(
            ctx,
            GetCredentialRequest.Builder()
                .addCredentialOption(
                    GetGoogleIdOption.Builder()
                        .setServerClientId(clientId)
                        .setFilterByAuthorizedAccounts(somenteContasJaUsadas)
                        .setAutoSelectEnabled(somenteContasJaUsadas)
                        .build()
                )
                .build(),
        ).credential
}
