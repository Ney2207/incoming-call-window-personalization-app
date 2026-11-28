package com.customcall.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface AppDestination {
    @Serializable
    data object HomeDashboard : AppDestination

    @Serializable
    data object ThemeStudio : AppDestination

    @Serializable
    data object ContactRules : AppDestination

    @Serializable
    data object PermissionWizard : AppDestination
}