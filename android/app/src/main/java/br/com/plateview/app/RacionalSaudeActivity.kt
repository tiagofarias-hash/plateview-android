package br.com.plateview.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle

/** Abre a política de privacidade (exigido pelo Health Connect) e fecha na hora. */
class RacionalSaudeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.API_URL.trimEnd('/') + "/privacidade"))) }
        finish()
    }
}
