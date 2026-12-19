package com.onyxmoon.appletvremote.v2

import com.onyxmoon.appletvremote.v2.ui.DrawerDragLogic
import com.onyxmoon.appletvremote.v2.ui.PrimaryBottomButton
import com.onyxmoon.appletvremote.v2.ui.RemoteLayoutSpec
import com.onyxmoon.appletvremote.v2.ui.SecondaryControlId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RemoteLayoutSpecTest {
    @Test
    fun mainScreenExposesOnlyBackPlayPauseAndMenuWhileSecondaryControlsLiveInDrawer() {
        assertEquals(
            listOf(
                PrimaryBottomButton.BACK,
                PrimaryBottomButton.PLAY_PAUSE,
                PrimaryBottomButton.MENU,
            ),
            RemoteLayoutSpec.primaryBottomButtons,
        )
        assertEquals(listOf("Back", "Play / Pause", "Menu"), RemoteLayoutSpec.primaryBottomButtons.map { it.label })

        val drawerControls = RemoteLayoutSpec.drawerControls
        assertTrue(
            drawerControls.containsAll(
                listOf(
                    SecondaryControlId.SKIP_BACK_10,
                    SecondaryControlId.SKIP_FWD_10,
                    SecondaryControlId.MUTE,
                    SecondaryControlId.VOL_DOWN,
                    SecondaryControlId.VOL_UP,
                    SecondaryControlId.SIRI,
                    SecondaryControlId.KEYBOARD,
                    SecondaryControlId.CAPTIONS,
                    SecondaryControlId.APPS,
                    SecondaryControlId.LIVE_TV,
                    SecondaryControlId.INPUT_MODE_TOGGLE,
                )
            )
        )
    }

    @Test
    fun dragHandleOpensOnUpwardSwipeAndClosesOnDownwardSwipe() {
        // Closed -> upward drag (negative Y delta beyond threshold) opens drawer
        assertTrue(DrawerDragLogic.resolveOpenState(currentlyOpen = false, totalDragDyPx = -95f, thresholdPx = 72f))
        // Closed -> tiny upward nudge stays closed
        assertFalse(DrawerDragLogic.resolveOpenState(currentlyOpen = false, totalDragDyPx = -30f, thresholdPx = 72f))
        // Open -> downward drag (positive Y delta beyond threshold) closes drawer
        assertFalse(DrawerDragLogic.resolveOpenState(currentlyOpen = true, totalDragDyPx = 95f, thresholdPx = 72f))
        // Open -> tiny downward nudge stays open
        assertTrue(DrawerDragLogic.resolveOpenState(currentlyOpen = true, totalDragDyPx = 25f, thresholdPx = 72f))
    }

    @Test
    fun remoteScreenUsesExpandedWeightTouchSurfaceAndVerticalDragDrawer() {
        val screenFile = sequenceOf(
            File("src/main/kotlin/com/onyxmoon/appletvremote/v2/ui/RemoteScreen.kt"),
            File("app/src/main/kotlin/com/onyxmoon/appletvremote/v2/ui/RemoteScreen.kt"),
        ).first { it.exists() }
        val src = screenFile.readText()

        assertTrue("RemoteScreen must wire RemoteLayoutSpec.primaryBottomButtons", src.contains("RemoteLayoutSpec.primaryBottomButtons"))
        assertTrue("Touch surface container must expand with weight(1f)", src.contains(".weight(1f)") && src.contains("TouchSurfaceCard"))
        assertTrue("Drag button must use detectVerticalDragGestures + DrawerDragLogic", src.contains("detectVerticalDragGestures") && src.contains("DrawerDragLogic.resolveOpenState"))
    }
}
