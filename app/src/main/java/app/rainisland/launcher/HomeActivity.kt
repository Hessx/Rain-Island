package app.rainisland.launcher

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import app.rainisland.launcher.ui.HomeScreen
import app.rainisland.launcher.ui.RainTheme

/**
 * The screen Android opens when Rain-island is the home app.
 * singleTask in the manifest keeps Home from stacking copies of this screen.
 */
class HomeActivity : ComponentActivity() {
    private val model: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            RainTheme {
                HomeScreen(model)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Reload when the person comes home, so installs and removals show up
        // without a background poll.
        model.refresh()
    }
}
