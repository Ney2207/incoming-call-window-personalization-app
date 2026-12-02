package com.customcall

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.customcall.feature.interceptor.coordinator.IncomingCallCoordinator
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    private val incomingCallCoordinator: IncomingCallCoordinator by inject()

    private val runtimePermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { _ ->
        // Re-evaluate GSM listener registration as soon as runtime permissions are granted
        incomingCallCoordinator.start()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        requestMissingRuntimePermissions()

        setContent {
            App()
        }
    }

    override fun onResume() {
        super.onResume()
        // Re-trigger coordinator startup when returning from the Permission Wizard
        incomingCallCoordinator.start()
    }

    private fun requestMissingRuntimePermissions() {
        val requiredPermissions = buildList {
            add(Manifest.permission.READ_PHONE_STATE)
            add(Manifest.permission.ANSWER_PHONE_CALLS)
            add(Manifest.permission.READ_CONTACTS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val missingPermissions = requiredPermissions.filter { permission ->
            ContextCompat.checkSelfPermission(this, permission) !=
                PackageManager.PERMISSION_GRANTED
        }

        if (missingPermissions.isNotEmpty()) {
            runtimePermissionsLauncher.launch(missingPermissions.toTypedArray())
        }
    }
}