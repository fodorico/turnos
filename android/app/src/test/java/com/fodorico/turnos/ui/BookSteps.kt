package com.fodorico.turnos.ui

import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick

/** Goes forward through the booking's screens ("service", "pro", "time", "confirm") to [step]. */
internal fun ComposeContentTestRule.toBookStep(step: String) {
    repeat(4) {
        waitForIdle()
        val there = onAllNodesWithTag("book_step_$step").fetchSemanticsNodes().isNotEmpty()
        if (!there && onAllNodesWithTag("book_next").fetchSemanticsNodes().isNotEmpty()) onNodeWithTag("book_next").performClick()
    }
    waitForIdle()
}
