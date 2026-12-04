package br.com.plateview.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.plateview.app.ui.PlateViewApp
import br.com.plateview.app.ui.TemaPlateView

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Garante que os lembretes continuam agendados (ex.: depois de atualizar o app).
        br.com.plateview.app.lembretes.Lembretes.agendarTodos(this)
        setContent {
            val tema by vm.tema.collectAsStateWithLifecycle()
            val escuro = when (tema) {
                AppViewModel.TEMA_CLARO -> false
                AppViewModel.TEMA_ESCURO -> true
                else -> isSystemInDarkTheme()
            }
            // Ícones da barra de status e de navegação acompanham o tema escolhido (senão somem no modo claro forçado).
            LaunchedEffect(escuro) {
                val estilo = if (escuro) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = estilo, navigationBarStyle = estilo)
            }
            TemaPlateView(escuro = escuro) { PlateViewApp(vm) }
        }
    }
}
