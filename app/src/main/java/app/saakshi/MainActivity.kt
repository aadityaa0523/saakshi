package app.saakshi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.saakshi.ui.navigation.SaakshiNavGraph
import app.saakshi.ui.theme.SaakshiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as SaakshiApp
        setContent {
            SaakshiTheme {
                SaakshiNavGraph(
                    settingsRepository = app.settingsRepository,
                    rescueController = app.rescueController,
                    proofStore = app.proofStore,
                )
            }
        }
    }
}
