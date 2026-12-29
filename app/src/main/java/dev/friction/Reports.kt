package dev.friction

import android.app.*
import android.content.Intent
import java.time.*
import kotlinx.coroutines.flow.first

/** Hourly WorkManager reconciliation. No exact alarms and no wake-up during quiet hours. */
suspend fun notifyReports(store: Store) {
    val now = ZonedDateTime.now()
    val p = store.options.value
    val app = store.app
    val manager = app.getSystemService(NotificationManager::class.java)
    if (!manager.areNotificationsEnabled() || now.hour !in 8..21) return
    suspend fun report(channel: String, title: String, id: Int, from: LocalDate) {
        if (p["sent/$channel"] == today) return
        val rows = store.dao.attempts().first().filter { it.day >= from.toString() }
        if (rows.isEmpty()) return
        manager.createNotificationChannel(
            NotificationChannel(channel, title, NotificationManager.IMPORTANCE_LOW)
        )
        val intent = Intent(app, MainActivity::class.java).putExtra("review", true)
        val tap =
            PendingIntent.getActivity(
                app,
                id,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val summary =
            "${rows.count{it.state=="declined"}} pauses · ${rows.count{it.granted>0}} sessions"
        val notification =
            Notification.Builder(app, channel)
                .setSmallIcon(R.drawable.mark)
                .setContentTitle(title)
                .setContentText(summary)
                .setVisibility(Notification.VISIBILITY_SECRET)
                .setAutoCancel(true)
                .setContentIntent(tap)
                .build()
        runCatching {
            manager.notify(id, notification)
            store.put("sent/$channel" to today)
        }
    }
    if (now.hour < p.num("reportHour", 20)) return
    if (p.on("weekly") && now.dayOfWeek.value == p.num("reportDay", 7))
        report("weekly", "Your week in review", 2, now.toLocalDate().minusDays(6))
    if (p.on("monthly") && now.plusDays(1).dayOfMonth == 1)
        report("monthly", "Your month in review", 3, now.toLocalDate().withDayOfMonth(1))
}
