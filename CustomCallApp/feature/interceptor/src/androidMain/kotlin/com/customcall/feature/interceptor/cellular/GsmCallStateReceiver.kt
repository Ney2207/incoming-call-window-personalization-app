package com.customcall.feature.interceptor.cellular

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import com.customcall.core.model.CallSource
import com.customcall.core.model.CallState
import com.customcall.core.model.IncomingCallEvent
import com.customcall.core.model.contract.CallEventDispatcher
import com.customcall.core.model.contract.CallRepository
import com.customcall.core.model.util.IdentifierNormalizer
import com.customcall.feature.interceptor.coordinator.IncomingCallCoordinator
import com.customcall.feature.interceptor.session.CallSessionRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Manifest-declared [BroadcastReceiver] for `android.intent.action.PHONE_STATE`.
 * Wakes the process on incoming GSM calls even if HyperOS killed background listeners,
 * and ensures [IncomingCallCoordinator] and [CellularCallStateMonitor] are active.
 */
class GsmCallStateReceiver : BroadcastReceiver(), KoinComponent {

    private val coordinator: IncomingCallCoordinator by inject()
    private val sessionRegistry: CallSessionRegistry by inject()
    private val eventDispatcher: CallEventDispatcher by inject()
    private val callRepository: CallRepository by inject()

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        // Ensure coordinator & TelephonyCallback are registered now that READ_PHONE_STATE is granted
        coordinator.start()

        val stateStr = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        @Suppress("DEPRECATION")
        val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)?.trim().orEmpty()

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val currentSession = sessionRegistry.getCurrentSession()
                val gsmSession = currentSession?.takeIf { it.event.source == CallSource.PHONE_GSM }

                when (stateStr) {
                    TelephonyManager.EXTRA_STATE_RINGING -> {
                        if (gsmSession != null) return@launch
                        val settings = runCatching { callRepository.observeAppSettings().first() }.getOrNull()
                        if (settings != null && CallSource.PHONE_GSM !in settings.enabledSources) {
                            return@launch
                        }

                        val normalized = IdentifierNormalizer.normalizePhoneNumber(incomingNumber)
                            .ifBlank { "private_number" }
                        val displayName = incomingNumber.ifBlank { "Incoming Call" }
                        val event = IncomingCallEvent(
                            callId = "gsm_receiver_${System.currentTimeMillis()}",
                            source = CallSource.PHONE_GSM,
                            callerName = displayName,
                            callerIdentifier = normalized,
                            avatarUri = null,
                            hasAnswerAction = true,
                            hasDeclineAction = true,
                            timestamp = System.currentTimeMillis(),
                        )
                        if (sessionRegistry.registerOrUpdateIncomingCall(event)) {
                            eventDispatcher.dispatchIncomingCall(event)
                        }
                    }

                    TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                        if (gsmSession != null && gsmSession.state == CallState.RINGING) {
                            eventDispatcher.updateCallState(gsmSession.event.callId, CallState.ANSWERED)
                        }
                    }

                    TelephonyManager.EXTRA_STATE_IDLE -> {
                        if (gsmSession != null) {
                            eventDispatcher.updateCallState(gsmSession.event.callId, CallState.ENDED)
                            eventDispatcher.clearActiveCall(gsmSession.event.callId)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}