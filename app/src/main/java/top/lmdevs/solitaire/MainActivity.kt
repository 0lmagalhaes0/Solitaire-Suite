package top.lmdevs.solitaire

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.viewModels
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.lifecycle.viewmodel.compose.viewModel
import top.lmdevs.solitaire.ui.GameScreen
import top.lmdevs.solitaire.ui.MenuScreen
import top.lmdevs.solitaire.ui.ThemeScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        setContent { SolitaireApp() }
    }

    private val model: AppViewModel by viewModels()

    override fun onStart() {
        super.onStart()
        model.audio.onForeground(true)
    }

    override fun onStop() {
        super.onStop()
        model.audio.onForeground(false)
    }
}

@Composable
fun SolitaireApp(vm: AppViewModel = viewModel()) {
    val th = vm.theme
    BackHandler(enabled = vm.screen != Screen.MENU) { vm.goMenu() }
    MaterialTheme {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(th.tableTop, th.tableBottom)))
        ) {
            Box(Modifier.fillMaxSize().systemBarsPadding()) {
                when (vm.screen) {
                    Screen.MENU -> MenuScreen(vm)
                    Screen.GAME -> GameScreen(vm)
                    Screen.THEMES -> ThemeScreen(vm)
                }
            }
        }
    }
}
