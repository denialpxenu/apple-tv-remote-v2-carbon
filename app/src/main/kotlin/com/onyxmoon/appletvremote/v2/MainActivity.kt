package com.onyxmoon.appletvremote.v2

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import com.onyxmoon.appletvremote.v2.data.AndroidCredentialStore
import com.onyxmoon.appletvremote.v2.discovery.NsdDiscoverySource
import com.onyxmoon.appletvremote.v2.siri.AndroidSiriAudioStreamer
import com.onyxmoon.appletvremote.v2.ui.OnyxCarbonRemoteTheme
import com.onyxmoon.appletvremote.v2.ui.RemoteController
import com.onyxmoon.appletvremote.v2.ui.RemoteScreen

class MainActivity : ComponentActivity() {
    private lateinit var controller: RemoteController
    private var pendingSiriStart = false

    private val requestMicPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted && pendingSiriStart) {
            pendingSiriStart = false
            controller.startSiriPushToTalk()
        } else {
            pendingSiriStart = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val credStore = AndroidCredentialStore(applicationContext)
        val discovery = NsdDiscoverySource(applicationContext) { credStore.pairedDeviceIds() }
        val siriStreamer = AndroidSiriAudioStreamer()
        val displayName = "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "Onyx Remote v2" }
        controller = RemoteController(
            discovery = discovery,
            credentialStore = credStore,
            siriStreamer = siriStreamer,
            clientDisplayName = displayName,
        )

        setContent {
            OnyxCarbonRemoteTheme {
                val state by controller.uiState.collectAsState()
                RemoteScreen(
                    state = state,
                    onSelectDevice = controller::selectDevice,
                    onRefreshDevices = controller::refreshDevices,
                    onAddManualDevice = controller::addManualDevice,
                    onToggleSimulator = controller::toggleLocalSimulator,
                    onForgetDevice = controller::forgetSelectedDevice,
                    onSubmitPin = controller::submitPin,
                    onCancelPairing = controller::cancelPairing,
                    onButton = controller::sendButton,
                    onTouch = controller::sendTouch,
                    onPowerToggle = controller::togglePower,
                    onSkipBy = controller::skipBy,
                    onTrackStep = controller::sendTrackStep,
                    onToggleCaptions = controller::toggleCaptions,
                    onToggleMute = controller::toggleMute,
                    onSendText = controller::sendKeyboardText,
                    onBackspaceText = controller::sendKeyboardBackspace,
                    onClearText = controller::clearKeyboardText,
                    onRefreshKeyboardText = controller::refreshKeyboardText,
                    onStartSiri = ::handleSiriPressStart,
                    onStopSiri = controller::stopSiriPushToTalk,
                    onRefreshApps = controller::refreshApps,
                    onLaunchApp = controller::launchApp,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        controller.onAppResumed()
    }

    private fun handleSiriPressStart() {
        val hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            controller.startSiriPushToTalk()
        } else {
            pendingSiriStart = true
            requestMicPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> {
                if (controller.handleHardwareVolumeKey(volumeUp = true)) true
                else super.onKeyDown(keyCode, event)
            }
            KeyEvent.KEYCODE_VOLUME_DOWN -> {
                if (controller.handleHardwareVolumeKey(volumeUp = false)) true
                else super.onKeyDown(keyCode, event)
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        controller.close()
    }
}
