package com.onyxmoon.appletvremote.v2.ui

enum class PrimaryBottomButton(val label: String) {
    BACK("Back"),
    PLAY_PAUSE("Play / Pause"),
    MENU("Menu"),
}

enum class SecondaryControlId {
    INPUT_MODE_TOGGLE,
    SKIP_BACK_10,
    SKIP_FWD_10,
    PREV_TRACK,
    NEXT_TRACK,
    MUTE,
    VOL_DOWN,
    VOL_UP,
    SIRI,
    KEYBOARD,
    CAPTIONS,
    APPS,
    LIVE_TV,
}

object RemoteLayoutSpec {
    val primaryBottomButtons: List<PrimaryBottomButton> = listOf(
        PrimaryBottomButton.BACK,
        PrimaryBottomButton.PLAY_PAUSE,
        PrimaryBottomButton.MENU,
    )

    val drawerControls: Set<SecondaryControlId> = setOf(
        SecondaryControlId.INPUT_MODE_TOGGLE,
        SecondaryControlId.SKIP_BACK_10,
        SecondaryControlId.SKIP_FWD_10,
        SecondaryControlId.PREV_TRACK,
        SecondaryControlId.NEXT_TRACK,
        SecondaryControlId.MUTE,
        SecondaryControlId.VOL_DOWN,
        SecondaryControlId.VOL_UP,
        SecondaryControlId.SIRI,
        SecondaryControlId.KEYBOARD,
        SecondaryControlId.CAPTIONS,
        SecondaryControlId.APPS,
        SecondaryControlId.LIVE_TV,
    )
}

object DrawerDragLogic {
    fun resolveOpenState(
        currentlyOpen: Boolean,
        totalDragDyPx: Float,
        thresholdPx: Float = 72f,
    ): Boolean {
        val safeThreshold = thresholdPx.coerceAtLeast(16f)
        return if (!currentlyOpen) {
            totalDragDyPx <= -safeThreshold
        } else {
            totalDragDyPx < safeThreshold
        }
    }
}
