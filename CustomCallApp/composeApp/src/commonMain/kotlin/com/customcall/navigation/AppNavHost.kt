package com.customcall.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.customcall.feature.customizer.ui.ContactRulesRoute
import com.customcall.feature.customizer.ui.PermissionWizardRoute
import com.customcall.feature.customizer.ui.ThemeStudioRoute
import com.customcall.ui.dashboard.HomeDashboardScreen

@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = AppDestination.HomeDashboard,
        modifier = modifier,
    ) {
        composable<AppDestination.HomeDashboard> {
            HomeDashboardScreen(
                onNavigateToThemeStudio = {
                    navController.navigateSingleTop(AppDestination.ThemeStudio)
                },
                onNavigateToContactRules = {
                    navController.navigateSingleTop(AppDestination.ContactRules)
                },
                onNavigateToPermissionWizard = {
                    navController.navigateSingleTop(AppDestination.PermissionWizard)
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        composable<AppDestination.ThemeStudio> {
            SubScreenScaffold(
                title = "Theme Studio",
                onNavigateBack = { navController.navigateUp() },
            ) { innerModifier ->
                ThemeStudioRoute(modifier = innerModifier)
            }
        }

        composable<AppDestination.ContactRules> {
            SubScreenScaffold(
                title = "Contact Rules",
                onNavigateBack = { navController.navigateUp() },
            ) { innerModifier ->
                ContactRulesRoute(modifier = innerModifier)
            }
        }

        composable<AppDestination.PermissionWizard> {
            SubScreenScaffold(
                title = "Permission & OEM Setup",
                onNavigateBack = { navController.navigateUp() },
            ) { innerModifier ->
                PermissionWizardRoute(modifier = innerModifier)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubScreenScaffold(
    title: String,
    onNavigateBack: () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = title) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Navigate back",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        content(
            Modifier
                .fillMaxSize()
                .padding(innerPadding),
        )
    }
}

private fun NavHostController.navigateSingleTop(destination: AppDestination) {
    navigate(destination) {
        launchSingleTop = true
    }
}