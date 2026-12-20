package app.saakshi.drill

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.saakshi.ui.screens.DemoScreen
import app.saakshi.ui.theme.SaakshiTheme

/** A separate package and sandbox. Incoming intents can never supply data or a live callback. */
class DrillActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent {
            SaakshiTheme { DemoScreen(onBack = { finish() }) }
        }
    }
}
