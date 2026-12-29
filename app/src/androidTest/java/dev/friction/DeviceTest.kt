package dev.friction

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.*
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*

class DeviceTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun practice() {
        with(ui) {
            waitUntil(6000) { onAllNodesWithText("Continue").fetchSemanticsNodes().isNotEmpty() }
            repeat(2) {
                onNodeWithText("Continue").performClick()
                waitForIdle()
                Thread.sleep(300)
            }
            onNodeWithText("Try a question").performClick()
            onNodeWithContentDescription("3").performClick()
            onNodeWithContentDescription("Confirm").performClick()
            onNodeWithText("I've changed my mind").performClick()
            onNodeWithText("Try a question").assertExists()
        }
    }

    @Test
    fun database() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, Local::class.java).build()
        val dao = db.journal()
        val a = dao.open("one", emptyMap())
        assertEquals(a.id, dao.open("one", emptyMap()).id)
        assertEquals(2, dao.open("two", emptyMap()).number)
        assertEquals(1, dao.open("three", mapOf("individual" to "true")).number)
        db.close()
    }

    @Test
    fun navigation() {
        val store = (ui.activity.application as Friction).store
        runBlocking { store.put("step" to "9") }
        try {
            ui.waitUntil(5000) { ui.onAllNodesWithText("Apps").fetchSemanticsNodes().isNotEmpty() }
            listOf("Apps", "Insights", "Awards", "Settings", "Home").forEach {
                ui.onAllNodesWithText(it).onLast().performClick()
                ui.waitForIdle()
            }
            ui.onNodeWithText("Times you chose to stop today").assertExists()
        } finally {
            runBlocking { store.put("step" to "0") }
        }
    }
}
