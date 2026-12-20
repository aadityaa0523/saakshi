package app.saakshi.ui.navigation

import android.os.BatteryManager
import android.content.Intent
import app.saakshi.rescue.RescueActivity
import app.saakshi.core.RescueState
import app.saakshi.ui.permissions.PermissionHelper
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.saakshi.SaakshiApp
import app.saakshi.core.SaakshiSettings
import app.saakshi.data.SettingsRepository
import app.saakshi.proof.ProofStore
import app.saakshi.proof.VerifierScreen
import app.saakshi.service.RescueController
import app.saakshi.service.RidingService
import app.saakshi.ui.screens.DemoScreen
import app.saakshi.ui.screens.HomeScreen
import app.saakshi.ui.screens.WitnessScreen
import app.saakshi.ui.screens.OnboardingScreen
import app.saakshi.ui.screens.PermissionScreen
import app.saakshi.ui.screens.SettingsScreen
import app.saakshi.ui.theme.SaakshiBlack
import app.saakshi.ui.theme.SaakshiYellow
import kotlinx.coroutines.launch

object Routes {
    const val ONBOARDING = "onboarding"
    const val PERMISSIONS = "permissions"
    const val HOME = "home"
    const val WITNESS = "witness"
    const val DEMO = "demo"
    const val VERIFIER = "verifier"
    const val SETTINGS = "settings"
}

@Composable
fun SaakshiNavGraph(
    settingsRepository: SettingsRepository,
    rescueController: RescueController,
    proofStore: ProofStore,
    witnessRequested: Boolean = false,
    consumeWitnessRequest: () -> Unit = {},
) {
    val context = LocalContext.current
    val app = context.applicationContext as SaakshiApp
    val settingsOrNull by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = null)
    val rescueSnapshot by rescueController.snapshot.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var rideStartBatteryPct by remember { mutableStateOf<Int?>(null) }
    var rideStartTimeMs by remember { mutableStateOf<Long?>(null) }

    val settings: SaakshiSettings? = settingsOrNull
    if (settings == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SaakshiBlack),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = SaakshiYellow)
        }
        return
    }

    LaunchedEffect(settings.impactThresholdG) {
        rescueController.updateThresholdG(settings.impactThresholdG.toDouble())
    }
    // The foreground service owns live state. A saved preference cannot resurrect an interrupted ride.
    fun showRescue() {
        context.startActivity(Intent(context, RescueActivity::class.java))
    }
    LifecycleResumeEffect(rescueSnapshot.state) {
        if (rescueSnapshot.state == RescueState.COUNTDOWN || rescueSnapshot.state == RescueState.RESCUE) showRescue()
        onPauseOrDispose {}
    }

    val navController = rememberNavController()

    LaunchedEffect(witnessRequested) {
        if (witnessRequested) {
            // An entry shortcut may only show the witness card. Never displace active rescue,
            // replace an open incident, request a permission, or place a call.
            if (rescueController.snapshot.value.state == RescueState.IDLE &&
                navController.currentDestination?.route == Routes.HOME) {
                navController.navigate(Routes.WITNESS) { launchSingleTop = true }
            }
            consumeWitnessRequest()
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
    ) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                initialProfile = settings.profile,
                onSaveProfile = { profile ->
                    scope.launch {
                        settingsRepository.saveOnboardingProfile(profile)
                        val nextRoute = if (PermissionHelper.inspect(context).coreRideReady) {
                            Routes.HOME
                        } else {
                            Routes.PERMISSIONS
                        }
                        navController.navigate(nextRoute) {
                            popUpTo(Routes.HOME)
                            launchSingleTop = true
                        }
                    }
                },
            )
        }

        composable(Routes.PERMISSIONS) {
            PermissionScreen(
                onContinue = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.HOME)
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(Routes.HOME) {
            HomeScreen(
                settings = settings,
                onLanguage = { lang ->
                    scope.launch {
                        settingsRepository.setPreferredLanguage(lang)
                        app.setGuideLanguage(lang)
                    }
                },
                rescueSnapshot = rescueSnapshot,
                onToggleRide = { active ->
                    scope.launch {
                        if (active) {
                            rideStartBatteryPct = runCatching {
                                context.getSystemService(BatteryManager::class.java)
                                    ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                            }.getOrNull()
                            rideStartTimeMs = System.currentTimeMillis()
                            RidingService.start(context)
                        } else {
                            rideStartBatteryPct = null
                            rideStartTimeMs = null
                            rescueController.stopRide()
                            if (rescueController.snapshot.value.state == RescueState.IDLE) RidingService.stop(context)
                        }
                    }
                },
                onWitness = { navController.navigate(Routes.WITNESS) { launchSingleTop = true } },
                onProfile = { navController.navigate(Routes.ONBOARDING) },
                onRescue = { showRescue() },
                onOpenDemo = { navController.navigate(Routes.DEMO) },
                onOpenVerifier = { navController.navigate(Routes.VERIFIER) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenPermissions = { navController.navigate(Routes.PERMISSIONS) },
            )
        }

        composable(Routes.WITNESS) {
            WitnessScreen(settings.profile.preferredLanguage) { navController.popBackStack() }
        }

        composable(Routes.DEMO) {
            DemoScreen(
                initialLanguage = settings.profile.preferredLanguage,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                settings = settings,
                heavyModelsLoaded = app.areHeavyModelsLoaded(),
                rideStartBatteryPct = rideStartBatteryPct,
                rideStartTimeMs = rideStartTimeMs,
                onThresholdChange = { threshold ->
                    scope.launch {
                        settingsRepository.setImpactThresholdG(threshold)
                        rescueController.updateThresholdG(threshold.toDouble())
                    }
                },
                onLanguageChange = { lang ->
                    scope.launch {
                        settingsRepository.setPreferredLanguage(lang)
                        app.setGuideLanguage(lang)
                    }
                },
                onEditProfileAndContacts = { navController.navigate(Routes.ONBOARDING) },
                onDeleteAllData = {
                    scope.launch {
                        rescueController.stopRide()
                        if (rescueController.snapshot.value.state != RescueState.IDLE) return@launch
                        RidingService.stop(context)
                        rescueController.resetSession()
                        app.clearSavedProofs()
                        settingsRepository.clearAllData()
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.HOME) { inclusive = true }
                        }
                    }
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.VERIFIER) {
            VerifierScreen(
                proofStore = proofStore,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
