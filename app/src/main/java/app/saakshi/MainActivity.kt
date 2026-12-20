package app.saakshi

import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import app.saakshi.core.AppLanguage
import app.saakshi.core.words
import app.saakshi.ui.navigation.SaakshiNavGraph
import app.saakshi.ui.theme.SaakshiTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var witnessRequested by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        val app = application as SaakshiApp
        witnessRequested = savedInstanceState == null && intent.action == WITNESS_ACTION
        lifecycleScope.launch(Dispatchers.IO) {
            app.settingsRepository.settings.map { it.profile.preferredLanguage }
                .distinctUntilChanged().collect { publishWitnessShortcut(it) }
        }
        setContent {
            SaakshiTheme {
                SaakshiNavGraph(
                    settingsRepository = app.settingsRepository,
                    rescueController = app.rescueController,
                    proofStore = app.proofStore,
                    witnessRequested = witnessRequested,
                    consumeWitnessRequest = { witnessRequested = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == WITNESS_ACTION) witnessRequested = true
    }

    // A dynamic shortcut can reuse the current activity without clearing an in-progress report.
    private fun publishWitnessShortcut(language: AppLanguage) {
        val manager = getSystemService(ShortcutManager::class.java) ?: return
        val title = language.words("Witness help", "गवाह सहायता", "సాక్షి సహాయం")
        runCatching {
            if (manager.isRateLimitingActive) return
            val existing = manager.dynamicShortcuts.firstOrNull { it.id == WITNESS_ID }
            if (existing?.shortLabel?.toString() == title) return
            val shortcut = ShortcutInfo.Builder(this, WITNESS_ID)
                .setShortLabel(title)
                .setLongLabel(language.words("I witnessed a crash", "मैंने दुर्घटना देखी", "ప్రమాదం చూశాను"))
                .setIcon(Icon.createWithResource(this, R.drawable.ic_saakshi))
                .setIntent(Intent(this, MainActivity::class.java).apply {
                    action = WITNESS_ACTION
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }).build()
            manager.addDynamicShortcuts(listOf(shortcut))
        } // The home button remains usable on launchers that do not support shortcuts.
    }

    private companion object {
        const val WITNESS_ID = "witness"
        const val WITNESS_ACTION = "app.saakshi.action.WITNESS"
    }
}
