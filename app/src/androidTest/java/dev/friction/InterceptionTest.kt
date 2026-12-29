package dev.friction

import android.app.UiAutomation
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*

/** Run only on an isolated emulator with the service enabled and Clock installed. */
class InterceptionTest {
    @Test
    fun clockSession() {
        Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("isolated") == "yes")
        val inst = InstrumentationRegistry.getInstrumentation()
        val ui = inst.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        val app = inst.targetContext.applicationContext as Friction
        val s = app.store
        val target = "com.google.android.deskclock"
        fun shell(line: String) {
            ui.executeShellCommand(line).use {
                android.os.ParcelFileDescriptor.AutoCloseInputStream(it).readBytes()
            }
        }
        fun foreground() = ui.rootInActiveWindow?.packageName?.toString()
        fun waitFor(predicate: () -> Boolean) {
            for (i in 0..50) {
                if (predicate()) return
                Thread.sleep(150)
            }
            fail("Timed out in " + foreground())
        }
        fun nodes(n: AccessibilityNodeInfo): List<AccessibilityNodeInfo> =
            listOf(n) + (0 until n.childCount).flatMap { n.getChild(it)?.let(::nodes).orEmpty() }
        fun press(key: String) {
            val node =
                nodes(ui.rootInActiveWindow).lastOrNull {
                    (it.text?.toString() == key || it.contentDescription?.toString() == key) &&
                        it.isClickable
                }
            if (node != null) {
                assertTrue(node.performAction(AccessibilityNodeInfo.ACTION_CLICK))
                return
            }
            val t =
                nodes(ui.rootInActiveWindow).lastOrNull {
                    it.text?.toString() == (if (key == "Confirm") "✓" else key)
                } ?: error("No key at stage " + if (key == "Confirm") "confirm" else "input")
            val r = android.graphics.Rect()
            t.getBoundsInScreen(r)
            shell("input tap ${r.centerX()} ${r.centerY()}")
        }
        runBlocking {
            s.dao.invalidate(target)
            s.put(
                "apps" to target,
                "active" to "true",
                "step" to "9",
                "consent" to "true",
                "progressive" to "false",
                "level" to "1",
                "minutes" to "1,2,5",
            )
        }
        waitFor { s.connected.value }
        fun open() {
            shell(
                "am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p $target"
            )
            waitFor { foreground() == "dev.friction" && s.request.value != null }
            Thread.sleep(700)
        }
        shell("input keyevent HOME")
        Thread.sleep(600)
        open()
        press("I've changed my mind")
        waitFor {
            s.request.value == null && foreground() != target && foreground() != "dev.friction"
        }
        Thread.sleep(800)
        assertNotEquals(target, foreground())
        open()
        val id = s.request.value!!.attempt!!.id
        press("0")
        Thread.sleep(400)
        press("Confirm")
        waitFor { s.request.value?.attempt?.errors == 1 }
        assertEquals(id, s.request.value!!.attempt!!.id)
        Thread.sleep(500)
        val parts =
            nodes(ui.rootInActiveWindow)
                .mapNotNull { it.text?.toString() }
                .first { it.matches(Regex("[0-9]+ [−+] [0-9]+")) }
                .split(" ")
        val answer = parts[0].toInt() + parts[2].toInt() * (if (parts[1] == "+") 1 else -1)
        answer.toString().forEachIndexed { index, digit ->
            press(digit.toString())
            val expected = answer.toString().take(index + 1)
            waitFor {
                val visible = nodes(ui.rootInActiveWindow)
                visible.count { it.text?.toString() == expected } >= if (index == 0) 2 else 1
            }
        }
        press("Confirm")
        waitFor { s.request.value?.attempt?.solved == 1 }
        Thread.sleep(500)
        press("1 min")
        waitFor { foreground() == target && s.request.value == null }
        Thread.sleep(61000)
        waitFor { s.request.value?.reason?.startsWith("Your time") == true }
        Thread.sleep(600)
        press("Request more time")
        waitFor { s.request.value?.attempt?.extra == true }
        assertNotEquals(id, s.request.value!!.attempt!!.id)
        Thread.sleep(500)
        press("I've changed my mind")
    }
}
