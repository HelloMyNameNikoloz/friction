package dev.friction

import android.accessibilityservice.AccessibilityService
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.*
import android.telecom.TelecomManager
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import java.time.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.*

data class Request(
    val pkg: String,
    val attempt: Attempt? = null,
    val reason: String = "",
    val left: Long = Long.MAX_VALUE,
    val message: String = "",
)

data class Lease(
    val row: Attempt,
    val end: Long,
    val policy: Int,
    var since: Long = 0,
    var away: Long = 0,
)

fun Context.launchers() =
    packageManager.queryIntentActivities(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
        0,
    )

fun Context.homePackages() =
    packageManager
        .queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            PackageManager.MATCH_DEFAULT_ONLY,
        )
        .map { it.activityInfo.packageName }

fun Context.safe(pkg: String) =
    pkg == packageName ||
        pkg in homePackages() ||
        pkg == getSystemService(TelecomManager::class.java)?.defaultDialerPackage ||
        listOf(
                "android",
                "com.android.systemui",
                "com.google.android.gms",
                "com.android.phone",
                "com.android.settings",
                "com.android.emergency",
                "com.samsung.android.incallui",
            )
            .contains(pkg) ||
        listOf(
                "permissioncontroller",
                "packageinstaller",
                "dialer",
                "emergency",
                "incallui",
                "accessibility",
                "talkback",
                "settings",
            )
            .any { pkg.contains(it, true) }

class Monitor : AccessibilityService() {
    private val store
        get() = (application as Friction).store

    private val p
        get() = store.options.value

    private val dao
        get() = store.dao

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutex = Mutex()

    private fun serial(block: suspend () -> Unit) = scope.launch { mutex.withLock { block() } }

    private var foreground = ""
    private var lease: Lease? = null
    private var timer: Job? = null
    private var covered = 0L
    private var signature = ""
    private var unlock = 0L
    private val receiver =
        object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                serial {
                    if (i.action == Intent.ACTION_SCREEN_OFF) {
                        pause()
                        if (lease?.let { p.rule(it.row.pkg).on("lock") } == true) revoke()
                        foreground = ""
                    } else if (i.action == Intent.ACTION_USER_PRESENT) {
                        unlock = now()
                        val time = LocalTime.now().toSecondOfDay() / 60
                        if (
                            inside(time, p.num("wakeStart", 240), p.num("wakeEnd", 600)) &&
                                p["wake"]?.toLongOrNull()?.local?.toLocalDate().toString() != today
                        ) {
                            store.put("wake" to unlock.toString())
                        }
                    }
                }
            }
        }

    override fun onServiceConnected() {
        store.connected.value = true
        store.monitor = this
        ContextCompat.registerReceiver(
            this,
            receiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        scope.launch {
            store.options.collect {
                serial {
                    coverage()
                    val target = store.request.value?.pkg ?: lease?.row?.pkg
                    if (target != null && (!enabled(target))) {
                        pause()
                        revoke()
                        store.request.value = null
                    } else if (lease != null) checkSession()
                }
            }
        }
        scope.launch {
            while (isActive) {
                delay(60000)
                serial { coverage() }
            }
        }
    }

    private fun enabled(pkg: String) =
        p.on("consent") && p.on("active") && pkg in p.apps() && !safe(pkg)

    private suspend fun coverage() {
        val t = now()
        val key =
            p.filterKeys {
                    !it.startsWith("sent/") && it != "wake" && it != "theme" && it != "accent"
                }
                .toSortedMap()
                .toString()
        val live =
            p.on("active") &&
                p.on("consent") &&
                p.apps().any { packageManager.getLaunchIntentForPackage(it) != null }
        if (!live && covered == 0L) return
        val continuous = covered != 0L && key == signature && t >= covered
        val date = t.local.toLocalDate()
        val midnight = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (continuous && covered < midnight) {
            dao.day(date.minusDays(1).toString())?.let { dao.record(it.copy(through = midnight)) }
            store.scope.launch { store.reconcile() }
        }
        val old = dao.day(date.toString())
        val start = if (continuous && covered <= midnight) midnight else t
        val budgets = p.apps().map { it to p.rule(it).limit() }.filter { it.second > 0 }
        val shared = p.num("shared")
        val day =
            old
                ?: Day(
                    packages = p["apps"].orEmpty(),
                    start = start,
                    budgets = shared > 0 || budgets.isNotEmpty(),
                    nightStart = if (p.on("night")) p.num("start", 1320) else -1,
                    nightEnd = p.num("end", 300),
                )
        val rows = dao.list()
        dao.record(
            day.copy(
                through = t,
                valid =
                    live &&
                        day.valid &&
                        (old == null || continuous) &&
                        day.zone == ZoneId.systemDefault().id,
                wake = p["wake"]?.toLongOrNull() ?: 0,
                within =
                    day.within &&
                        (shared <= 0 || rows.sumOf { it.used } <= shared * 60000L) &&
                        budgets.all { (pkg, minutes) ->
                            rows.filter { it.pkg == pkg }.sumOf { it.used } <= minutes * 60000L
                        },
            )
        )
        covered = if (live) t else 0
        signature = key
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        val pkg = e.packageName?.toString() ?: return
        if (
            pkg == "android" ||
                pkg == "com.android.systemui" ||
                e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        )
            return
        serial {
            if (getSystemService(KeyguardManager::class.java).isKeyguardLocked) return@serial
            store.last.value = now()
            if (pkg == foreground) return@serial
            foreground = pkg
            if (pkg == packageName && store.request.value != null) return@serial
            pause()
            val old = store.request.value
            if (old != null && pkg != old.pkg) {
                if (pkg in homePackages()) {
                    decline(old)
                } else {
                    if (!safe(pkg) && p.rule(old.pkg).on("restart"))
                        old.attempt?.let { dao.save(it.copy(solved = 0)) }
                    store.request.value = null
                }
            }
            if (!enabled(pkg)) return@serial
            val l = lease
            if (l != null && l.row.pkg == pkg) {
                val absence = p.rule(pkg).num("absence")
                if (
                    absence > 0 &&
                        l.away > 0 &&
                        SystemClock.elapsedRealtime() - l.away >= absence * 1000L
                )
                    revoke()
                else {
                    checkSession()
                    return@serial
                }
            }
            revoke()
            if (store.request.value == null) intercept(pkg) else launchGate()
        }
    }

    private suspend fun pause() {
        val l = lease ?: return
        if (l.since == 0L) return
        val stop = SystemClock.elapsedRealtime()
        val a = dao.get(l.row.id) ?: return revoke()
        dao.save(a.copy(used = a.used + (minOf(stop, l.end) - l.since).coerceAtLeast(0)))
        l.since = 0
        l.away = stop
        if (p.rule(a.pkg).on("immediate")) revoke()
    }

    private fun revoke() {
        lease = null
        timer?.cancel()
        getSystemService(NotificationManager::class.java).cancel(1)
    }

    private suspend fun checkSession() {
        val l = lease ?: return
        val a = l.row
        val clock = SystemClock.elapsedRealtime()
        val visible = foreground == a.pkg
        if (l.since != 0L) {
            val current = dao.get(a.id) ?: return revoke()
            dao.save(
                current.copy(used = current.used + (minOf(clock, l.end) - l.since).coerceAtLeast(0))
            )
            l.since = 0
        }
        val rule = p.rule(a.pkg)
        val left = dao.list().remaining(a.pkg, p)
        if (
            clock >= l.end ||
                a.authorized.local.toLocalDate().toString() != today ||
                rule.shield() > l.policy ||
                left <= 0
        ) {
            revoke()
            if (visible) {
                if (clock >= l.end) {
                    store.request.value =
                        Request(a.pkg, reason = "Your time is up. · ${a.granted} min")
                    launchGate()
                } else intercept(a.pkg)
            }
            return
        }
        if (visible) {
            l.since = clock
            l.away = 0
        }
        timer?.cancel()
        timer = scope.launch {
            delay(minOf(l.end - clock, 60000 - now() % 60000, left))
            serial { checkSession() }
        }
    }

    private suspend fun intercept(pkg: String, extra: Boolean = false) {
        val rows = dao.list()
        val left = rows.remaining(pkg, p)
        val rule = p.rule(pkg)
        val reason =
            when {
                rule.shield() == 4 -> "Shield active"
                rule.durations().none { it * 60000L <= left } ->
                    "No session fits your current limits."
                else -> ""
            }
        val recent = rows.filter { now() - it.at in 0..300000 }
        val message =
            when {
                !p.on("observations", true) -> ""
                recent.lastOrNull()?.let { it.pkg == pkg && now() - it.at < 60000 } == true ->
                    "You were here ${(now()-recent.last().at)/1000} seconds ago."
                recent.size == 2 -> "Three attempts in five minutes."
                now() - unlock < 60000 -> "You unlocked less than a minute ago."
                else -> ""
            }
        store.request.value =
            Request(pkg, if (reason == "") dao.open(pkg, p, extra) else null, reason, left, message)
        launchGate()
    }

    private fun launchGate() {
        runCatching {
                startActivity(
                    Intent(this, Gate::class.java)
                        .addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                        )
                )
            }
            .onFailure {
                store.request.value = null
                store.last.value = 0
            }
    }

    private suspend fun decline(r: Request) {
        r.attempt?.let { dao.save(it.copy(state = "declined")) }
        store.request.value = null
        store.scope.launch {
            store.reconcile()
            refresh(store)
        }
    }

    fun respond(r: Request, action: Int, elapsed: Long = 0) = serial {
        if (store.request.value !== r) return@serial
        val a = r.attempt
        when {
            action == -2 -> {
                foreground = ""
                decline(r)
            }
            action == -3 && r.reason.startsWith("Your time") -> intercept(r.pkg, true)
            a == null || !enabled(a.pkg) -> return@serial
            action <= 0 && a.solved < a.needed -> {
                val next =
                    a.copy(
                        solved = a.solved + if (action == 0) 1 else 0,
                        errors = a.errors + if (action < 0) 1 else 0,
                        elapsed = a.elapsed + elapsed,
                    )
                dao.save(next)
                store.request.value = r.copy(attempt = next)
            }
            action > 0 && a.solved == a.needed -> {
                val rule = p.rule(a.pkg)
                if (
                    action !in rule.durations() ||
                        dao.list().remaining(a.pkg, p) < action * 60000L ||
                        rule.shield() > minOf(a.needed, 3) ||
                        (rule.shield() > 0 && a.level < 5)
                ) {
                    intercept(a.pkg)
                    return@serial
                }
                val done = a.copy(state = "granted", granted = action, authorized = now())
                dao.save(done)
                val clock = SystemClock.elapsedRealtime()
                lease = Lease(done, clock + action * 60000L, rule.shield(), clock)
                foreground = a.pkg
                if (p.on("notify")) countdown(action)
                checkSession()
                store.request.value = null
            }
        }
    }

    private fun countdown(minutes: Int) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("session", "Sessions", NotificationManager.IMPORTANCE_LOW)
        )
        runCatching {
            manager.notify(
                1,
                Notification.Builder(this, "session")
                    .setSmallIcon(R.drawable.mark)
                    .setContentTitle("Friction")
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
                    .setWhen(now() + minutes * 60000L)
                    .setTimeoutAfter(minutes * 60000L)
                    .build(),
            )
        }
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        store.connected.value = false
        store.monitor = null
        store.request.value = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        store.connected.value = false
        store.monitor = null
        store.request.value = null
        runCatching { unregisterReceiver(receiver) }
        scope.cancel()
        revoke()
        super.onDestroy()
    }
}
