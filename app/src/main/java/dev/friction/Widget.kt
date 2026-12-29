package dev.friction

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import androidx.glance.*
import androidx.glance.appwidget.*
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.flow.first

class WidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = Summary()
}

suspend fun refresh(store: Store) {
    Summary().updateAll(store.app)
}

class Summary : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = (context.applicationContext as Friction).store
        val history = s.dao.attempts().first()
        val rows = history.filter { it.day == today }
        val p = s.options.value
        val live = s.connected.value && p.on("active") && p.apps().isNotEmpty()
        val latest = s.dao.awards().first().lastOrNull()
        val left = rows.remaining("", mapOf("shared" to (p["shared"] ?: "0")))
        val used = rows.sumOf { it.used }
        val week =
            (6 downTo 0).map { i ->
                history.count {
                    it.day == java.time.LocalDate.now().minusDays(i.toLong()).toString()
                }
            }
        val valid = verified(history, s.dao.days().first()).associateBy { it.date }
        var streak = 0
        while (valid[java.time.LocalDate.now().minusDays(streak + 1L)]?.usage == 0L) streak++
        val light =
            p["theme"] == "Light" ||
                (p["theme"] == "System" && context.resources.configuration.uiMode and 48 == 16)
        val fg = if (light) Color.Black else Color.White
        val bg =
            if (light) Color.White else if (p["theme"] == "Dark") Color(0xff141416) else Color.Black
        val tint = if (light) Color(0xff087C54) else Color(0xff4ADE9A)
        provideContent {
            val wide = LocalSize.current.width.value > 200
            Column(GlanceModifier.fillMaxSize().background(bg).padding(14.dp)) {
                Text(
                    "Friction  ·  " + if (live) "On" else "Off",
                    style = TextStyle(color = ColorProvider(tint)),
                )
                Text(
                    "${rows.count{it.state=="declined"}} pauses",
                    style = TextStyle(color = ColorProvider(fg), fontSize = 22.sp),
                )
                if (wide)
                    Text(
                        (if (used > 0 || live) duration(used) else "—") +
                            if (left < Long.MAX_VALUE) " · ${duration(left)} left" else "",
                        style = TextStyle(color = ColorProvider(fg)),
                    )
                if (wide && LocalSize.current.height.value > 180) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        week.forEach { n ->
                            Box(
                                GlanceModifier.width(14.dp)
                                    .height((2 + 30 * n / week.max().coerceAtLeast(1)).dp)
                                    .background(if (n > 0) tint else Color.Gray)
                            ) {}
                            Spacer(GlanceModifier.width(6.dp))
                        }
                    }
                    Text("$streak clear days", style = TextStyle(color = ColorProvider(fg)))
                }
                if (wide && latest != null && LocalSize.current.height.value > 215)
                    Text(medals[latest.number - 1], style = TextStyle(color = ColorProvider(fg)))
            }
        }
    }
}
