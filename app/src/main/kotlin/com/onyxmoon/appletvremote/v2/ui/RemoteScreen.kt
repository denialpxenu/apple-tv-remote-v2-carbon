package com.onyxmoon.appletvremote.v2.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onyxmoon.appletvremote.v2.BuildConfig
import com.onyxmoon.appletvremote.v2.protocol.AppleTvApp
import com.onyxmoon.appletvremote.v2.protocol.AppleTvDevice
import com.onyxmoon.appletvremote.v2.protocol.HidCommand
import com.onyxmoon.appletvremote.v2.protocol.InputAction
import com.onyxmoon.appletvremote.v2.protocol.SystemStatus
import com.onyxmoon.appletvremote.v2.protocol.TouchAction

private val CarbonBg = Color(0xFF0B1120)
private val SlateSurface = Color(0xFF1E293B)
private val SlateDrawer = Color(0xFF152033)
private val SlateCard = Color(0xFF131C2E)
private val SlateBorder = Color(0xFF334155)
private val IndigoPrimary = Color(0xFF6366F1)
private val IndigoDeep = Color(0xFF312E81)
private val EmeraldOk = Color(0xFF34D399)
private val RoseAlert = Color(0xFFFB7185)
private val TextPrimary = Color(0xFFF1F5F9)
private val TextSecondary = Color(0xFF94A3B8)

private val OnyxCarbonScheme = darkColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color.White,
    secondary = Color(0xFF818CF8),
    background = CarbonBg,
    surface = SlateSurface,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    outline = SlateBorder,
)

@Composable
fun OnyxCarbonRemoteTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = OnyxCarbonScheme, content = content)
}

@Composable
fun RemoteScreen(
    state: RemoteUiState,
    onSelectDevice: (AppleTvDevice) -> Unit,
    onRefreshDevices: () -> Unit,
    onAddManualDevice: (name: String, host: String, port: Int) -> Unit,
    onToggleSimulator: () -> Unit,
    onForgetDevice: () -> Unit,
    onSubmitPin: (String) -> Unit,
    onCancelPairing: () -> Unit,
    onButton: (HidCommand, InputAction) -> Unit,
    onTouch: (Int, Int, TouchAction) -> Unit,
    onPowerToggle: () -> Unit,
    onSkipBy: (Double) -> Unit,
    onTrackStep: (Boolean) -> Unit,
    onToggleCaptions: () -> Unit,
    onToggleMute: () -> Unit,
    onSendText: (String) -> Unit,
    onBackspaceText: () -> Unit,
    onClearText: () -> Unit,
    onRefreshKeyboardText: () -> Unit,
    onStartSiri: () -> Unit,
    onStopSiri: () -> Unit,
    onRefreshApps: () -> Unit,
    onLaunchApp: (bundleId: String, name: String) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val dragThresholdPx = with(density) { 44.dp.toPx() }

    var dropdownExpanded by remember { mutableStateOf(false) }
    var controlsDrawerOpen by remember { mutableStateOf(false) }
    var useDpadMode by remember { mutableStateOf(false) }
    var showLiveTv by remember { mutableStateOf(false) }
    var showKeyboardDialog by remember { mutableStateOf(false) }
    var showAppsDialog by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }

    fun tapHaptic() = haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    fun holdHaptic() = haptics.performHapticFeedback(HapticFeedbackType.LongPress)

    Box(modifier = Modifier.fillMaxSize().background(CarbonBg)) {
        Scaffold(
            containerColor = CarbonBg,
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CarbonBg)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                onClick = {
                                    tapHaptic()
                                    dropdownExpanded = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = SlateSurface,
                                border = BorderStroke(1.dp, if (state.isConnected) IndigoPrimary else SlateBorder),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        state.isConnected -> EmeraldOk
                                                        state.isConnecting -> IndigoPrimary
                                                        else -> TextSecondary
                                                    }
                                                ),
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = state.selectedDevice?.name ?: "Choose an Apple TV",
                                            color = TextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Icon(RemoteIcons.ChevronDown, contentDescription = "Select Apple TV", tint = TextSecondary)
                                }
                            }

                            DropdownMenu(
                                expanded = dropdownExpanded,
                                onDismissRequest = { dropdownExpanded = false },
                                modifier = Modifier.background(SlateSurface),
                            ) {
                                if (state.devices.isEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("No Apple TVs discovered yet", color = TextSecondary) },
                                        onClick = {
                                            dropdownExpanded = false
                                            onRefreshDevices()
                                        },
                                    )
                                } else {
                                    for (device in state.devices) {
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(device.name, color = TextPrimary, fontWeight = FontWeight.Medium)
                                                    Text(
                                                        text = "${device.host} · " + if (device.isPaired) "Paired" else "PIN required",
                                                        color = if (device.isPaired) EmeraldOk else TextSecondary,
                                                        fontSize = 12.sp,
                                                    )
                                                }
                                            },
                                            onClick = {
                                                tapHaptic()
                                                dropdownExpanded = false
                                                onSelectDevice(device)
                                            },
                                        )
                                    }
                                }
                                HorizontalDivider(color = SlateBorder)
                                DropdownMenuItem(
                                    text = { Text("Rescan Wi-Fi", color = TextPrimary) },
                                    leadingIcon = { Icon(RemoteIcons.Refresh, null, tint = IndigoPrimary) },
                                    onClick = {
                                        dropdownExpanded = false
                                        onRefreshDevices()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Add Apple TV by IP…", color = TextPrimary) },
                                    leadingIcon = { Icon(RemoteIcons.Plus, null, tint = IndigoPrimary) },
                                    onClick = {
                                        dropdownExpanded = false
                                        showManualDialog = true
                                    },
                                )
                                if (state.selectedDevice?.isPaired == true) {
                                    DropdownMenuItem(
                                        text = { Text("Forget / Unpair selected TV", color = RoseAlert) },
                                        onClick = {
                                            dropdownExpanded = false
                                            onForgetDevice()
                                        },
                                    )
                                }
                                if (BuildConfig.ENABLE_DEMO_SIMULATOR) {
                                    HorizontalDivider(color = SlateBorder)
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (state.simulatorEnabled) "Stop Demo Simulator"
                                                else "Start Local Demo Simulator (PIN ${state.simulatorPin})",
                                                color = Color(0xFF818CF8),
                                            )
                                        },
                                        onClick = {
                                            dropdownExpanded = false
                                            onToggleSimulator()
                                        },
                                    )
                                }
                            }
                        }

                        Surface(
                            onClick = {
                                holdHaptic()
                                onPowerToggle()
                            },
                            enabled = state.isConnected,
                            shape = CircleShape,
                            color = if (state.powerState == SystemStatus.Awake && state.isConnected) IndigoDeep else SlateSurface,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.size(46.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    RemoteIcons.Power,
                                    contentDescription = "Power Wake or Sleep",
                                    tint = if (state.isConnected) TextPrimary else TextSecondary,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = state.statusMessage,
                            color = TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (state.isConnected) {
                            Text(
                                text = state.powerState.name,
                                color = EmeraldOk,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            // Non-scrolling full-height layout: expanded hero swipe pad + 3 primary bottom buttons + drag handle
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    if (useDpadMode) {
                        ClickpadDpadCard(
                            modifier = Modifier.fillMaxSize(),
                            enabled = state.isConnected,
                            onButton = { cmd, act ->
                                if (act == InputAction.Hold) holdHaptic() else tapHaptic()
                                onButton(cmd, act)
                            },
                        )
                    } else {
                        TouchSurfaceCard(
                            modifier = Modifier.fillMaxSize(),
                            enabled = state.isConnected,
                            onTouch = onTouch,
                            onSelect = { action ->
                                if (action == InputAction.Hold) holdHaptic() else tapHaptic()
                                onButton(HidCommand.Select, action)
                            },
                        )
                    }
                }

                // Primary Bottom 3-Button Row: ONLY Back, Play / Pause, and Menu
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (primary in RemoteLayoutSpec.primaryBottomButtons) {
                        when (primary) {
                            PrimaryBottomButton.BACK -> PrimaryRemoteButton(
                                modifier = Modifier.weight(1f),
                                enabled = state.isConnected,
                                icon = RemoteIcons.Back,
                                label = primary.label,
                                highlighted = false,
                                onTap = { tapHaptic(); onButton(HidCommand.Menu, InputAction.SingleTap) },
                                onLongPress = { holdHaptic(); onButton(HidCommand.Menu, InputAction.Hold) },
                            )
                            PrimaryBottomButton.PLAY_PAUSE -> PrimaryRemoteButton(
                                modifier = Modifier.weight(1.2f),
                                enabled = state.isConnected,
                                icon = RemoteIcons.PlayPause,
                                label = primary.label,
                                highlighted = true,
                                onTap = { tapHaptic(); onButton(HidCommand.PlayPause, InputAction.SingleTap) },
                            )
                            PrimaryBottomButton.MENU -> PrimaryRemoteButton(
                                modifier = Modifier.weight(1f),
                                enabled = state.isConnected,
                                icon = RemoteIcons.Tv,
                                label = primary.label,
                                highlighted = false,
                                onTap = { tapHaptic(); onButton(HidCommand.Home, InputAction.SingleTap) },
                                onDoubleTap = { tapHaptic(); onButton(HidCommand.Home, InputAction.DoubleTap) },
                                onLongPress = { holdHaptic(); onButton(HidCommand.Home, InputAction.Hold) },
                            )
                        }
                    }
                }

                // Bottom Drag Handle Button to swipe remaining controls into view
                ControlsDrawerDragHandle(
                    isOpen = false,
                    hasAttentionBadge = state.keyboardFocused || state.isSiriActive,
                    thresholdPx = dragThresholdPx,
                    onOpenChange = { next ->
                        if (next != controlsDrawerOpen) {
                            tapHaptic()
                            controlsDrawerOpen = next
                        }
                    },
                )
            }
        }

        // Dim scrim when secondary controls drawer is open
        AnimatedVisibility(
            visible = controlsDrawerOpen,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.58f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        tapHaptic()
                        controlsDrawerOpen = false
                    },
            )
        }

        // Swipe-in Bottom Secondary Controls Drawer
        AnimatedVisibility(
            visible = controlsDrawerOpen,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = SlateDrawer,
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ControlsDrawerDragHandle(
                        isOpen = true,
                        hasAttentionBadge = state.keyboardFocused || state.isSiriActive,
                        thresholdPx = dragThresholdPx,
                        onOpenChange = { next ->
                            if (next != controlsDrawerOpen) {
                                tapHaptic()
                                controlsDrawerOpen = next
                            }
                        },
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (useDpadMode) "Navigation: Clickpad D-Pad" else "Navigation: Touch Surface",
                                color = TextSecondary,
                                fontSize = 12.sp,
                            )
                            TextButton(onClick = {
                                tapHaptic()
                                useDpadMode = !useDpadMode
                            }) {
                                Text(if (useDpadMode) "Switch to Touchpad" else "Switch to D-Pad")
                            }
                        }

                        // Seek & Track Row: -10s | Prev | Next | +10s
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RemotePillButton(
                                modifier = Modifier.weight(1f),
                                enabled = state.isConnected,
                                icon = RemoteIcons.Rewind,
                                label = "-10s",
                                onClick = { tapHaptic(); onSkipBy(-10.0) },
                            )
                            OutlinedButton(
                                onClick = { tapHaptic(); onTrackStep(false) },
                                enabled = state.isConnected,
                                modifier = Modifier.weight(0.85f).height(52.dp),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp),
                            ) { Text("Prev", fontSize = 12.sp) }
                            OutlinedButton(
                                onClick = { tapHaptic(); onTrackStep(true) },
                                enabled = state.isConnected,
                                modifier = Modifier.weight(0.85f).height(52.dp),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp),
                            ) { Text("Next", fontSize = 12.sp) }
                            RemotePillButton(
                                modifier = Modifier.weight(1f),
                                enabled = state.isConnected,
                                icon = RemoteIcons.Forward,
                                label = "+10s",
                                onClick = { tapHaptic(); onSkipBy(10.0) },
                            )
                        }

                        // Volume Row: Mute | Vol - | Vol +
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RemotePillButton(
                                modifier = Modifier.weight(1f),
                                enabled = state.isConnected,
                                icon = RemoteIcons.Mute,
                                label = if (state.isMuted) "Unmute" else "Mute",
                                highlighted = state.isMuted,
                                onClick = { tapHaptic(); onToggleMute() },
                            )
                            RemotePillButton(
                                modifier = Modifier.weight(1f),
                                enabled = state.isConnected,
                                icon = RemoteIcons.VolDown,
                                label = "Vol −",
                                onClick = { tapHaptic(); onButton(HidCommand.VolumeDown, InputAction.SingleTap) },
                            )
                            RemotePillButton(
                                modifier = Modifier.weight(1f),
                                enabled = state.isConnected,
                                icon = RemoteIcons.VolUp,
                                label = "Vol +",
                                onClick = { tapHaptic(); onButton(HidCommand.VolumeUp, InputAction.SingleTap) },
                            )
                        }

                        // Siri Push-to-Talk + Android Keyboard
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SiriPushToTalkCard(
                                modifier = Modifier.weight(1f),
                                enabled = state.isConnected,
                                isActive = state.isSiriActive,
                                level = state.siriLevel,
                                onStart = { holdHaptic(); onStartSiri() },
                                onStop = { tapHaptic(); onStopSiri() },
                            )
                            RemotePillButton(
                                modifier = Modifier.weight(1f).height(60.dp),
                                enabled = state.isConnected,
                                icon = RemoteIcons.Keyboard,
                                label = if (state.keyboardFocused) "Keyboard ●" else "Keyboard",
                                highlighted = state.keyboardFocused,
                                onClick = {
                                    tapHaptic()
                                    onRefreshKeyboardText()
                                    showKeyboardDialog = true
                                },
                            )
                        }

                        // Secondary System Row: Captions | Apps | Live TV
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RemotePillButton(
                                modifier = Modifier.weight(1f),
                                enabled = state.isConnected,
                                icon = RemoteIcons.Captions,
                                label = if (state.captionsEnabled) "CC On" else "Captions",
                                highlighted = state.captionsEnabled,
                                onClick = { tapHaptic(); onToggleCaptions() },
                            )
                            RemotePillButton(
                                modifier = Modifier.weight(1f),
                                enabled = state.isConnected,
                                icon = RemoteIcons.Apps,
                                label = "Apps",
                                onClick = {
                                    tapHaptic()
                                    onRefreshApps()
                                    showAppsDialog = true
                                },
                            )
                            RemotePillButton(
                                modifier = Modifier.weight(1f),
                                enabled = state.isConnected,
                                icon = RemoteIcons.LiveTv,
                                label = "Live TV",
                                highlighted = showLiveTv,
                                onClick = { tapHaptic(); showLiveTv = !showLiveTv },
                            )
                        }

                        if (showLiveTv) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = SlateCard),
                                border = BorderStroke(1.dp, SlateBorder),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Live TV Guide & Channels", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedButton(
                                            onClick = { tapHaptic(); onButton(HidCommand.Guide, InputAction.SingleTap) },
                                            enabled = state.isConnected,
                                            modifier = Modifier.weight(1f),
                                        ) { Text("Guide") }
                                        OutlinedButton(
                                            onClick = { tapHaptic(); onButton(HidCommand.ChannelIncrement, InputAction.SingleTap) },
                                            enabled = state.isConnected,
                                            modifier = Modifier.weight(1f),
                                        ) { Text("Ch +") }
                                        OutlinedButton(
                                            onClick = { tapHaptic(); onButton(HidCommand.ChannelDecrement, InputAction.SingleTap) },
                                            enabled = state.isConnected,
                                            modifier = Modifier.weight(1f),
                                        ) { Text("Ch −") }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedButton(
                                            onClick = { tapHaptic(); onButton(HidCommand.PageUp, InputAction.SingleTap) },
                                            enabled = state.isConnected,
                                            modifier = Modifier.weight(1f),
                                        ) { Text("Page Up") }
                                        OutlinedButton(
                                            onClick = { tapHaptic(); onButton(HidCommand.PageDown, InputAction.SingleTap) },
                                            enabled = state.isConnected,
                                            modifier = Modifier.weight(1f),
                                        ) { Text("Page Down") }
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Physical Android volume buttons remain active on the main remote view.",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
                        )
                    }
                }
            }
        }
    }

    if (state.pairingDevice != null) {
        PinKeypadDialog(
            deviceName = state.pairingDevice.name,
            error = state.pairingError,
            busy = state.isPairingBusy,
            onDigitFeedback = ::tapHaptic,
            onSubmit = onSubmitPin,
            onCancel = onCancelPairing,
        )
    }

    if (showKeyboardDialog) {
        KeyboardInputDialog(
            remoteText = state.keyboardRemoteText,
            onSend = onSendText,
            onBackspace = onBackspaceText,
            onClear = onClearText,
            onDismiss = { showKeyboardDialog = false },
        )
    }

    if (showAppsDialog) {
        AppsPickerDialog(
            apps = state.apps,
            onLaunch = { bundle, name ->
                tapHaptic()
                onLaunchApp(bundle, name)
                showAppsDialog = false
            },
            onDismiss = { showAppsDialog = false },
        )
    }

    if (showManualDialog) {
        ManualDeviceDialog(
            onAdd = { name, host, port ->
                onAddManualDevice(name, host, port)
                showManualDialog = false
            },
            onDismiss = { showManualDialog = false },
        )
    }
}

@Composable
private fun ControlsDrawerDragHandle(
    isOpen: Boolean,
    hasAttentionBadge: Boolean,
    thresholdPx: Float,
    onOpenChange: (Boolean) -> Unit,
) {
    var dragAccum by remember(isOpen) { mutableFloatStateOf(0f) }
    val labelText = if (isOpen) "Drag down to hide controls" else "Swipe up for more controls"

    Surface(
        onClick = { onOpenChange(!isOpen) },
        shape = RoundedCornerShape(16.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, if (hasAttentionBadge) IndigoPrimary else SlateBorder),
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .semantics { contentDescription = labelText }
            .pointerInput(isOpen, thresholdPx) {
                detectVerticalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        dragAccum += dragAmount
                        val next = DrawerDragLogic.resolveOpenState(
                            currentlyOpen = isOpen,
                            totalDragDyPx = dragAccum,
                            thresholdPx = thresholdPx,
                        )
                        if (next != isOpen) {
                            onOpenChange(next)
                        }
                    },
                )
            },
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(if (hasAttentionBadge) IndigoPrimary else TextSecondary),
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isOpen) RemoteIcons.ChevronDown else RemoteIcons.ChevronUp,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (hasAttentionBadge && !isOpen) "$labelText ●" else labelText,
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun TouchSurfaceCard(
    modifier: Modifier,
    enabled: Boolean,
    onTouch: (Int, Int, TouchAction) -> Unit,
    onSelect: (InputAction) -> Unit,
) {
    var boxSize by remember { mutableStateOf(IntSize(1, 1)) }
    Card(
        modifier = modifier
            .onSizeChanged { boxSize = it }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onTap = { onSelect(InputAction.SingleTap) },
                    onLongPress = { onSelect(InputAction.Hold) },
                )
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragStart = { pos ->
                        val x = ((pos.x / boxSize.width.coerceAtLeast(1)) * 1000f).toInt().coerceIn(0, 1000)
                        val y = ((pos.y / boxSize.height.coerceAtLeast(1)) * 1000f).toInt().coerceIn(0, 1000)
                        onTouch(x, y, TouchAction.Press)
                    },
                    onDrag = { change, _ ->
                        val pos = change.position
                        val x = ((pos.x / boxSize.width.coerceAtLeast(1)) * 1000f).toInt().coerceIn(0, 1000)
                        val y = ((pos.y / boxSize.height.coerceAtLeast(1)) * 1000f).toInt().coerceIn(0, 1000)
                        onTouch(x, y, TouchAction.Hold)
                    },
                    onDragEnd = { onTouch(500, 500, TouchAction.Release) },
                )
            },
        colors = CardDefaults.cardColors(containerColor = SlateCard),
        border = BorderStroke(1.5.dp, if (enabled) IndigoPrimary.copy(alpha = 0.7f) else SlateBorder),
        shape = RoundedCornerShape(28.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(18.dp)) {
            val dotColor = if (enabled) SlateBorder else SlateBorder.copy(alpha = 0.45f)
            Box(Modifier.align(Alignment.TopCenter).size(6.dp).clip(CircleShape).background(dotColor))
            Box(Modifier.align(Alignment.BottomCenter).size(6.dp).clip(CircleShape).background(dotColor))
            Box(Modifier.align(Alignment.CenterStart).size(6.dp).clip(CircleShape).background(dotColor))
            Box(Modifier.align(Alignment.CenterEnd).size(6.dp).clip(CircleShape).background(dotColor))

            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = if (enabled) "Swipe to navigate" else "Not connected",
                    color = if (enabled) TextPrimary else TextSecondary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (enabled) "Tap to select · Hold for context menu" else "Pick an Apple TV from the dropdown",
                    color = TextSecondary,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun ClickpadDpadCard(
    modifier: Modifier,
    enabled: Boolean,
    onButton: (HidCommand, InputAction) -> Unit,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = SlateCard),
        border = BorderStroke(1.5.dp, if (enabled) IndigoPrimary.copy(alpha = 0.7f) else SlateBorder),
        shape = RoundedCornerShape(28.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            IconButton(
                onClick = { onButton(HidCommand.Up, InputAction.SingleTap) },
                enabled = enabled,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 24.dp).size(64.dp),
            ) {
                Icon(RemoteIcons.ChevronUp, "Up", tint = TextPrimary, modifier = Modifier.size(40.dp))
            }
            IconButton(
                onClick = { onButton(HidCommand.Down, InputAction.SingleTap) },
                enabled = enabled,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp).size(64.dp),
            ) {
                Icon(RemoteIcons.ChevronDown, "Down", tint = TextPrimary, modifier = Modifier.size(40.dp))
            }
            IconButton(
                onClick = { onButton(HidCommand.Left, InputAction.SingleTap) },
                enabled = enabled,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 28.dp).size(64.dp),
            ) {
                Icon(RemoteIcons.ChevronLeft, "Left", tint = TextPrimary, modifier = Modifier.size(40.dp))
            }
            IconButton(
                onClick = { onButton(HidCommand.Right, InputAction.SingleTap) },
                enabled = enabled,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 28.dp).size(64.dp),
            ) {
                Icon(RemoteIcons.ChevronRight, "Right", tint = TextPrimary, modifier = Modifier.size(40.dp))
            }
            Surface(
                shape = CircleShape,
                color = if (enabled) IndigoPrimary else SlateSurface,
                modifier = Modifier
                    .size(96.dp)
                    .pointerInput(enabled) {
                        if (!enabled) return@pointerInput
                        detectTapGestures(
                            onTap = { onButton(HidCommand.Select, InputAction.SingleTap) },
                            onLongPress = { onButton(HidCommand.Select, InputAction.Hold) },
                        )
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("OK", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
        }
    }
}

@Composable
private fun PrimaryRemoteButton(
    modifier: Modifier,
    enabled: Boolean,
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onTap: () -> Unit,
    onDoubleTap: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
) {
    val bgColor = when {
        !enabled -> SlateSurface.copy(alpha = 0.5f)
        highlighted -> IndigoPrimary
        else -> SlateSurface
    }
    val fgColor = when {
        !enabled -> TextSecondary
        highlighted -> Color.White
        else -> TextPrimary
    }
    Surface(
        modifier = modifier
            .height(64.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = onDoubleTap?.let { dt -> { dt() } },
                    onLongPress = onLongPress?.let { lp -> { lp() } },
                )
            },
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(1.dp, if (highlighted && enabled) IndigoPrimary else SlateBorder),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = label, tint = fgColor, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(3.dp))
            Text(
                text = label,
                color = fgColor,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RemotePillButton(
    modifier: Modifier,
    enabled: Boolean,
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = if (highlighted) IndigoPrimary else SlateSurface,
            contentColor = if (highlighted) Color.White else TextPrimary,
            disabledContainerColor = SlateSurface.copy(alpha = 0.5f),
            disabledContentColor = TextSecondary,
        ),
    ) {
        Icon(icon, label, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SiriPushToTalkCard(
    modifier: Modifier,
    enabled: Boolean,
    isActive: Boolean,
    level: Float,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    Surface(
        modifier = modifier
            .height(60.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        onStart()
                        tryAwaitRelease()
                        onStop()
                    },
                )
            },
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) IndigoPrimary else SlateSurface,
        border = BorderStroke(1.dp, if (isActive) Color.White else IndigoPrimary.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(RemoteIcons.Mic, "Siri Push to Talk", tint = if (enabled) Color.White else TextSecondary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isActive) "Listening…" else "Hold for Siri",
                    color = if (enabled) TextPrimary else TextSecondary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                )
            }
            if (isActive) {
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { level.coerceIn(0.08f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                    color = Color.White,
                    trackColor = IndigoDeep,
                )
            }
        }
    }
}

@Composable
private fun PinKeypadDialog(
    deviceName: String,
    error: String?,
    busy: Boolean,
    onDigitFeedback: () -> Unit,
    onSubmit: (String) -> Unit,
    onCancel: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = SlateSurface,
        title = { Text("Pair with $deviceName", color = TextPrimary, fontSize = 18.sp) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "Enter the 4-digit code shown on your Apple TV.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (idx in 0 until 4) {
                        val charStr = pin.getOrNull(idx)?.toString() ?: ""
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CarbonBg,
                            border = BorderStroke(
                                1.5.dp,
                                if (pin.length == idx) IndigoPrimary else SlateBorder,
                            ),
                            modifier = Modifier.size(width = 50.dp, height = 56.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(charStr, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                if (error != null) {
                    Text(error, color = RoseAlert, fontSize = 12.sp, textAlign = TextAlign.Center)
                }
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("CLR", "0", "DEL"),
                )
                for (row in rows) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        for (key in row) {
                            FilledTonalButton(
                                onClick = {
                                    onDigitFeedback()
                                    when (key) {
                                        "CLR" -> pin = ""
                                        "DEL" -> if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                        else -> if (pin.length < 4) pin += key
                                    }
                                },
                                enabled = !busy,
                                modifier = Modifier.weight(1f).height(46.dp),
                                contentPadding = PaddingValues(0.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = CarbonBg,
                                    contentColor = TextPrimary,
                                ),
                            ) {
                                Text(key, fontSize = if (key.length == 1) 18.sp else 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(pin) },
                enabled = !busy && pin.length == 4,
            ) { Text(if (busy) "Pairing…" else "Pair") }
        },
        dismissButton = {
            TextButton(onClick = onCancel, enabled = !busy) { Text("Cancel") }
        },
    )
}

@Composable
private fun KeyboardInputDialog(
    remoteText: String,
    onSend: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateSurface,
        title = { Text("Apple TV Keyboard", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (remoteText.isBlank()) "Current Apple TV field: (empty)" else "On TV: \"$remoteText\"",
                    color = TextSecondary,
                    fontSize = 12.sp,
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("Type or paste text to send") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = onBackspace, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("⌫") }
                OutlinedButton(onClick = onClear, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("Clear") }
                Button(
                    onClick = {
                        if (draft.isNotEmpty()) {
                            onSend(draft)
                            draft = ""
                        }
                    },
                    enabled = draft.isNotEmpty(),
                ) { Text("Send") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun AppsPickerDialog(
    apps: List<AppleTvApp>,
    onLaunch: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateSurface,
        title = { Text("Launch Apple TV App", color = TextPrimary) },
        text = {
            if (apps.isEmpty()) {
                Text("No launchable apps reported yet.", color = TextSecondary)
            } else {
                LazyColumn(modifier = Modifier.height(250.dp)) {
                    items(apps) { app ->
                        TextButton(
                            onClick = { onLaunch(app.bundleId, app.name) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(app.name, color = TextPrimary, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun ManualDeviceDialog(
    onAdd: (name: String, host: String, port: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("Apple TV") }
    var host by remember { mutableStateOf("") }
    var portStr by remember { mutableStateOf("49153") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateSurface,
        title = { Text("Add Apple TV by IP", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Label") }, singleLine = true)
                OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("IP Address (e.g. 192.168.1.42)") }, singleLine = true)
                OutlinedTextField(
                    value = portStr,
                    onValueChange = { portStr = it.filter { c -> c.isDigit() }.take(5) },
                    label = { Text("Companion Port") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name, host.trim(), portStr.toIntOrNull() ?: 49153) },
                enabled = host.isNotBlank(),
            ) { Text("Add & Pair") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
