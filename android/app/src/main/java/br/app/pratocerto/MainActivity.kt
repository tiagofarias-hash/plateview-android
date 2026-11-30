package br.app.pratocerto

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import br.app.pratocerto.ui.PratoCertoApp
import br.app.pratocerto.ui.TemaPratoCerto

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TemaPratoCerto { PratoCertoApp(vm) }
        }
    }
}
