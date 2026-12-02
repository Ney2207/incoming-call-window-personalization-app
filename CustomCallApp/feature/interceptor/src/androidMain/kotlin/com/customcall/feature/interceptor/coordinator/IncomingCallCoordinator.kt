package com.customcall.feature.interceptor.coordinator

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import com.customcall.core.model.CallState
import com.customcall.core.model.IncomingCallEvent
import com.customcall.core.model.contract.CallEventDispatcher
import com.customcall.core.model.contract.CallRepository
import com.customcall.feature.interceptor.audio.CallRingtoneSilencer
import com.customcall.feature.interceptor.cellular.CellularCallStateMonitor
import com.customcall.feature.interceptor.session.CallSessionRegistry
import com.customcall.feature.interceptor.ui.CallNotificationHelper
import com.customcall.feature.interceptor.ui.CallWindowManager
import com.customcall.feature.interceptor.ui.IncomingCallActivity
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class IncomingCallCoordinator(
    private val context: Context,
    private val sessionRegistry: CallSessionRegistry,
    private val eventDispatcher: CallEventDispatcher,
    private val callRepository: CallRepository,
    private val notificationHelper: CallNotificationHelper,
    private val windowManager: CallWindowManager,
    private val cellularCallStateMonitor: CellularCallStateMonitor,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val ringtoneSilencer: CallRingtoneSilencer = CallRingtoneSilencer(context),
) {

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val isStarted = AtomicBoolean(false)
    private var observationJob: Job? = null

    @Volatile
    private var presentedCallId: String? = null

    private val keyguardManager: KeyguardManager? by lazy {
        context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    }

    private val powerManager: PowerManager? by lazy {
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }

    fun start() {
        cellularCallStateMonitor.start()
        if (!isStarted.compareAndSet(false, true)) return

        observationJob = scope.launch {
            combine(
                eventDispatcher.activeCallEvent,
                eventDispatcher.callState,
            ) { event, state ->
                event to state
            }.collect { (event, state) ->
                if (event != null && state == CallState.RINGING) {
                    onIncomingCallRinging(event)
                } else {
                    onCallDismissed()
                }
            }
        }
    }

    fun stop() {
        if (!isStarted.compareAndSet(true, false)) return
        observationJob?.cancel()
        observationJob = null
        cellularCallStateMonitor.stop()
        scope.launch {
            onCallDismissed()
        }
    }

    private suspend fun onIncomingCallRinging(event: IncomingCallEvent) {
        if (presentedCallId == event.callId) return
        presentedCallId = event.callId

        val resolvedTheme = callRepository.resolveThemeForCall(event)
        sessionRegistry.attachResolvedTheme(event.callId, resolvedTheme)

        // Mute system/VoIP ringtone if this theme plays its own video audio
        if (!resolvedTheme.isMuted) {
            ringtoneSilencer.silenceSystemRingtone()
        } else {
            ringtoneSilencer.restoreSystemRingtone()
        }

        val isDeviceLockedOrAsleep = isScreenLockedOrOff()
        if (isDeviceLockedOrAsleep) {
            wakeScreenBriefly()
            if (windowManager.canDrawOverlays()) {
                // TYPE_APPLICATION_OVERLAY with FLAG_SHOW_WHEN_LOCKED stays above VoIP lock-screen UIs
                windowManager.show()
            } else {
                notificationHelper.showIncomingCallNotification(event)
                runCatching {
                    context.startActivity(IncomingCallActivity.createIntent(context, event.callId))
                }
            }
        } else {
            if (windowManager.canDrawOverlays()) {
                windowManager.show()
            } else {
                notificationHelper.showIncomingCallNotification(event)
            }
        }
    }

    private suspend fun onCallDismissed() {
        presentedCallId = null
        ringtoneSilencer.restoreSystemRingtone()
        notificationHelper.cancelNotification()
        windowManager.dismiss()
    }

    private fun isScreenLockedOrOff(): Boolean {
        val isLocked = keyguardManager?.isKeyguardLocked ?: false
        val isScreenOn = powerManager?.isInteractive ?: true
        return isLocked || !isScreenOn
    }

    @Suppress("DEPRECATION")
    private fun wakeScreenBriefly() {
        val pm = powerManager ?: return
        if (pm.isInteractive) return
        runCatching {
            val wakeLock = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "customcall:incoming_call_wake",
            )
            wakeLock.acquire(3_000L)
        }
    }
}