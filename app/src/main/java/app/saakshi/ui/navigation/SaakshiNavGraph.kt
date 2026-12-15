package app.saakshi.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.saakshi.core.SaakshiSettings
import app.saakshi.data.SettingsRepository
import app.saakshi.proof.ProofStore
import app.saakshi.proof.VerifierScreen
import app.saakshi.service.RescueController
import app.saakshi.service.RidingService
import app.saakshi.ui.screens.DemoScreen
import app.saakshi.ui.screens.HomeScreen
import app.saakshi.ui.screens.OnboardingScreen
import app.saakshi.ui.screens.PermissionScreen
import app.saakshi.ui.theme.SaakshiBlack
import app.saakshi.ui.theme.SaakshiYellow
import kotlinx.coroutines.launch

object Routes {
    const val ONBOARDING = "onboarding"
    const val PERMISSIONS = "permissions"
    const val HOME = "home"
    const val DEMO = "demo"
    const val VERIFIER = "verifier"
}

@Composable
fun SaakshiNavGraph(
    settingsRepository: SettingsRepository,
    rescueController: RescueController,
    proofStore: ProofStore,
) {
    val context = LocalContext.current
    val settingsOrNull by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = null)
    val rescueSnapshot by rescueController.snapshot.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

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

    // Sync persisted ride state & threshold into RescueController/RidingService on startup.
    LaunchedEffect(settings.impactThresholdG) {
        rescueController.updateThresholdG(settings.impactThresholdG.toDouble())
    }
    LaunchedEffect(settings.isRideActive) {
        if (settings.isRideActive) {
            rescueController.startRide()
            RidingService.start(context)
        } else {
            RidingService.stop(context)
            rescueController.stopRide()
        }
    }

    val startRoute = if (settings.profile.isOnboardingComplete()) {
        Routes.HOME
    } else {
        Routes.ONBOARDING
    }

    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = startRoute,
    ) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                initialProfile = settings.profile,
                onSaveProfile = { profile ->
                    scope.launch {
                        settingsRepository.saveOnboardingProfile(profile)
                        val nextRoute = if (settings.profile.isOnboardingComplete()) {
                            Routes.HOME
                        } else {
                            Routes.PERMISSIONS
                        }
                        navController.navigate(nextRoute) {
                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                        }
                    }
                },
            )
        }

        composable(Routes.PERMISSIONS) {
            PermissionScreen(
                onContinue = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.PERMISSIONS) { inclusive = true }
                    }
                },
            )
        }

        composable(Routes.HOME) {
            HomeScreen(
                settings = settings,
                rescueSnapshot = rescueSnapshot,
                onToggleRide = { active ->
                    scope.launch {
                        settingsRepository.setRideActive(active)
                        if (active) {
                            rescueController.startRide()
                            RidingService.start(context)
                        } else {
                            RidingService.stop(context)
                            rescueController.stopRide()
                        }
                    }
                },
                onOpenDemo = { navController.navigate(Routes.DEMO) },
                onOpenVerifier = { navController.navigate(Routes.VERIFIER) },
                onOpenPermissions = { navController.navigate(Routes.PERMISSIONS) },
                onEditProfile = { navController.navigate(Routes.ONBOARDING) },
            )
        }

        composable(Routes.DEMO) {
            DemoScreen(
                rescueSnapshot = rescueSnapshot,
                rescueController = rescueController,
                onOpenVerifier = { navController.navigate(Routes.VERIFIER) },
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
