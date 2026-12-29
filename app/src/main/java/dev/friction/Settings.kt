package dev.friction

import android.content.*
import android.os.*
import android.provider.Settings
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.compose.*
import java.time.*
import kotlinx.coroutines.*
import org.json.*

@Composable
fun Link(label: String, target: String) {
    val d = data.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 50.dp).clickable { d.go(target) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        T(label, 17, m = Modifier.weight(1f))
        T("›", 24, muted)
    }
}

@Composable
fun Toggle(label: String, value: Boolean, change: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable { change(!value) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        T(label, m = Modifier.weight(1f))
        Switch(value, change)
    }
}

@Composable
fun Guard(strict: Boolean, content: @Composable ((() -> Unit) -> Unit) -> Unit) {
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    content { block -> if (strict) pending = block else block() }
    if (pending != null)
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { pending = null },
            properties =
                DialogProperties(
                    usePlatformDefaultWidth = false,
                    securePolicy = SecureFlagPolicy.SecureOn,
                ),
        ) {
            Surface(Modifier.fillMaxSize()) {
                var a by remember { mutableStateOf(Attempt(pkg = strictTarget, level = 5)) }
                Challenge(Request(a.pkg, a, message = "Confirm protection change")) { action, _ ->
                    when (action) {
                        0 -> {
                            pending?.invoke()
                            pending = null
                        }
                        -1 -> a = a.copy(errors = a.errors + 1)
                        else -> pending = null
                    }
                }
            }
        }
}

private const val strictTarget = "dev.friction"

@Composable
fun Apps() {
    val d = data.current
    val p = prefs.current
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    var edit by remember { mutableStateOf("") }
    var list by remember { mutableStateOf(emptyList<Pair<String, String>>()) }
    LifecycleResumeEffect(Unit) {
        val job =
            d.s.scope.launch {
                list =
                    withContext(Dispatchers.IO) {
                        ctx.launchers()
                            .map { it.activityInfo.packageName }
                            .distinct()
                            .filterNot { ctx.safe(it) }
                            .map { it to ctx.title(it) }
                            .sortedBy { it.second.lowercase() }
                    }
            }
        onPauseOrDispose { job.cancel() }
    }
    if (edit != "") {
        BackHandler { edit = "" }
        Action("‹  " + ctx.title(edit), false) { edit = "" }
        Protection(edit)
        Schedules(edit)
        return
    }
    OutlinedTextField(
        query,
        { query = it },
        Modifier.fillMaxWidth(),
        singleLine = true,
        label = { T("Search apps", 15, muted) },
        shape = round,
    )
    val selected = p.apps()
    val suggested =
        setOf(
            "com.instagram.android",
            "com.zhiliaoapp.musically",
            "com.google.android.youtube",
            "com.reddit.frontpage",
        )
    val missing = selected - list.map { it.first }.toSet()
    if (list.isNotEmpty() && missing.isNotEmpty())
        BoxCard {
            T("Unavailable apps", 17, bold = true)
            missing.forEach { pkg ->
                Guard(p.on("strict") || p.rule(pkg).on("strict")) { check ->
                    Action("Remove $pkg", false) {
                        check { d.s.set("apps", (selected - pkg).joinToString(",")) }
                    }
                }
            }
        }
    val items =
        list
            .filter { it.second.contains(query, true) }
            .groupBy { if (it.first in selected) 0 else if (it.first in suggested) 1 else 2 }
    items.toSortedMap().forEach { (group, entries) ->
        T(listOf("Selected", "Suggested", "All apps")[group], 19, bold = true)
        BoxCard {
            entries.forEach { (pkg, name) ->
                val active = pkg in selected
                Guard(active && (p.on("strict") || p.rule(pkg).on("strict"))) { guard ->
                    Row(
                        Modifier.fillMaxWidth().clickable { edit = pkg }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AppIcon(pkg, 42)
                        T(name, 16, m = Modifier.weight(1f))
                        Switch(
                            active,
                            {
                                guard {
                                    d.s.set(
                                        "apps",
                                        (if (active) selected - pkg else selected + pkg)
                                            .joinToString(","),
                                    )
                                    if (active) d.s.scope.launch { d.s.dao.invalidate(pkg) }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
    if (list.isNotEmpty() && items.isEmpty()) T("No matching apps", 16, muted)
}

@Composable
fun Field(
    label: String,
    key: String,
    initial: String = "",
    prefix: String = "",
    valid: (String) -> Boolean = { true },
) {
    val d = data.current
    val p = prefs.current
    val saved = p.rule(prefix.removeSuffix("/"))[key] ?: initial
    var value by remember(prefix, key) { mutableStateOf(saved) }
    OutlinedTextField(
        value,
        { value = it.take(60) },
        Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label) },
        isError = !valid(value),
    )
    if (value != saved && valid(value)) {
        Guard(p.on("strict") || p.on(prefix + "strict")) { check ->
            Action("Save") { check { d.s.set(prefix + key, value) } }
        }
    }
}

@Composable
fun Flag(
    label: String,
    key: String,
    default: Boolean = false,
    pkg: String = "",
    guarded: Boolean = true,
) {
    val p = prefs.current
    val d = data.current
    val prefix = if (pkg == "") "" else "$pkg/"
    Guard(guarded && (p.on("strict") || p.on(prefix + "strict"))) { check ->
        Toggle(label, p.rule(pkg).on(key, default)) { check { d.s.set(prefix + key, it) } }
    }
}

@Composable
fun Pick(
    label: String,
    key: String,
    values: List<String>,
    default: Int,
    pkg: String = "",
    start: Int = 1,
) {
    val d = data.current
    val p = prefs.current
    T(label, 15, muted)
    Guard(p.on("strict") || p.rule(pkg).on("strict")) { check ->
        Choices(values, values[p.rule(pkg).num(key, default) - start]) { choice ->
            check {
                val prefix = if (pkg.isEmpty()) "" else "$pkg/"
                val selected = values.indexOf(choice) + start
                d.s.set(prefix + key, selected)
                if (key == "level" && selected > p.rule(pkg).num("cap", 5))
                    d.s.set(prefix + "cap", selected)
            }
        }
    }
}

@Composable
fun Protection(pkg: String = "") {
    val p = prefs.current.rule(pkg)
    val prefix = if (pkg == "") "" else "$pkg/"
    BoxCard {
        Flag("Progressive difficulty", "progressive", true, pkg)
        Pick(
            if (p.on("progressive", true)) "Minimum level" else "Fixed level",
            "level",
            levels,
            1,
            pkg,
        )
        if (p.on("progressive", true)) Pick("Maximum level", "cap", levels, 5, pkg)
        Pick("Minimum questions", "questions", listOf("1", "2", "3"), 1, pkg)
        if (pkg == "") Flag("Separate counter per app", "individual")
        val example = remember(p.num("level")) { Generator().next(p.num("level", 1)) }
        T(example.label, 23, mint, true)
    }
    BoxCard {
        T("Sessions", 21, bold = true)
        Field("Minutes, separated by commas", "minutes", "2,5,10,15", prefix) { v ->
            v.split(",").all { (it.trim().toIntOrNull() ?: 0) in 1..180 }
        }
        Field("Maximum minutes", "maxTime", "15", prefix) { (it.toIntOrNull() ?: 0) in 1..180 }
        Field("Daily minutes · 0 unlimited", "budget", "0", prefix) {
            (it.toIntOrNull() ?: -1) in 0..1440
        }
        Field("Weekend minutes", "weekend", p.num("budget").toString(), prefix) {
            (it.toIntOrNull() ?: -1) in 0..1440
        }
        var detailed by remember { mutableStateOf(false) }
        Action("Daily overrides", false) { detailed = !detailed }
        if (detailed)
            java.time.DayOfWeek.values().forEach { day ->
                Field(
                    day.name,
                    "day${day.value}",
                    if (day.value > 5) p.num("weekend", p.num("budget")).toString()
                    else p.num("budget").toString(),
                    prefix,
                ) {
                    (it.toIntOrNull() ?: -1) in 0..1440
                }
            }
        if (pkg == "")
            Field("Shared daily minutes · 0 unlimited", "shared", "0") {
                (it.toIntOrNull() ?: -1) in 0..1440
            }
        Flag("Relock on exit", "immediate", pkg = pkg)
        Flag("Relock on screen lock", "lock", pkg = pkg)
        Field("Relock after seconds away · 0 off", "absence", "0", prefix) {
            (it.toIntOrNull() ?: -1) in 0..86400
        }
    }
    BoxCard {
        Flag("Strict Mode", "strict", pkg = pkg)
        T(
            "Confirm changes with an Expert question. For emergency recovery, turn off Friction in Android Accessibility.",
            14,
            muted,
        )
        Flag("Restart progress on switch", "restart", pkg = pkg)
        Field("Cooldown after 3 errors · seconds", "cooldown", "0", prefix) {
            it.toIntOrNull() in listOf(0, 15, 30, 60, 300, 900)
        }
        Flag("Time Mirror", "mirror", pkg = pkg)
        Flag("Behavioral observations", "observations", true, pkg)
    }
}

@Composable
fun Schedules(pkg: String = "") {
    val d = data.current
    val p = prefs.current.rule(pkg)
    @Composable
    fun time(label: String, key: String, default: Int) {
        val value = p.num(key, default)
        val ctx = LocalContext.current
        Guard(p.on("strict")) { check ->
            Action(label + "    %02d:%02d".format(value / 60, value % 60), false) {
                android.app
                    .TimePickerDialog(
                        ctx,
                        { _, h, m ->
                            check { d.s.set((if (pkg == "") "" else "$pkg/") + key, h * 60 + m) }
                        },
                        value / 60,
                        value % 60,
                        true,
                    )
                    .show()
            }
        }
    }
    val policies = listOf("Expert", "Expert × 2", "Expert × 3", "Block")
    BoxCard {
        Flag("Morning Shield", "morning", pkg = pkg)
        if (pkg == "") {
            Flag("Fixed window", "fixedMorning")
            time("From", "wakeStart", 240)
            time("Until", "wakeEnd", 600)
            if (!p.on("fixedMorning"))
                Field("Minutes after first unlock", "morningLength", "60") {
                    (it.toIntOrNull() ?: 0) in 1..720
                }
        }
        Pick("Morning policy", "am", policies, 2, pkg)
    }
    BoxCard {
        Flag("Night Shield", "night", pkg = pkg)
        time("From", "start", 1320)
        time("Until", "end", 300)
        Pick("Night policy", "pm", policies, 2, pkg)
    }
}

@Composable
fun Personal() {
    val d = data.current
    val p = prefs.current
    BoxCard {
        Field("First name", "name")
        T("My intention", 16, muted)
        listOf(
                "Scroll less",
                "Improve concentration",
                "Protect my mornings",
                "Sleep earlier",
                "Reduce social media",
                "Build stronger discipline",
                "Recover personal time",
            )
            .forEach { goal ->
                Toggle(goal, p.on(goal)) { d.s.set(goal, it) }
            }
    }
}

@Composable
fun Health() {
    val d = data.current
    val p = prefs.current
    val ctx = LocalContext.current
    val connected by d.s.connected.collectAsStateWithLifecycle()
    val last by d.s.last.collectAsStateWithLifecycle()
    BoxCard {
        T(if (connected) "Service connected" else "Service disconnected", 20, bold = true)
        T(androidx.compose.ui.res.stringResource(R.string.disclosure), 15, muted)
        Toggle("I agree to local monitoring", p.on("consent")) { d.s.set("consent", it) }
        if (p.on("consent"))
            Action("Open Accessibility settings") {
                ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        if (p.num("step") >= 9) Flag("Enable protection", "active")
        T(
            "Last event   " +
                if (last > 0) last.local.toLocalTime().withNano(0).toString() else "—",
            14,
            muted,
        )
        T(
            "On Samsung, check Battery → Background usage limits. If Android restricts a sideloaded service, review App info before allowing restricted settings.",
            14,
            muted,
        )
    }
    if (p.num("step") >= 9) Action("Test a pause", false) { d.go("Practice") }
}

@Composable
fun Settings(route: String) {
    val d = data.current
    val ctx = LocalContext.current
    val p = prefs.current
    when (route) {
        "Protection" -> Protection()
        "Schedule" -> Schedules()
        "Health" -> Health()
        "Personal" -> Personal()
        "Privacy" -> Privacy()
        "Appearance" ->
            BoxCard {
                T("Appearance", 20, bold = true)
                Choices(listOf("System", "Light", "Dark", "OLED"), p["theme"] ?: "OLED") {
                    d.s.set("theme", it)
                }
                Choices(accents, p["accent"] ?: "Emerald") { d.s.set("accent", it) }
                Flag("Haptics", "haptics", true, guarded = false)
                Flag("Reduce motion", "motion", guarded = false)
                Flag("Reduce transparency", "opaque", guarded = false)
                if (Build.VERSION.SDK_INT >= 33)
                    Action("Language", false) {
                        ctx.startActivity(
                            Intent(
                                Settings.ACTION_APP_LOCALE_SETTINGS,
                                android.net.Uri.parse("package:${ctx.packageName}"),
                            )
                        )
                    }
            }
        else -> {
            BoxCard {
                Link(if (d.live) "Protection is on" else "Protection is off", "Health")
                Link("Protected apps", "Apps")
                Link("Difficulty & sessions", "Protection")
                Link("Morning & Night Shield", "Schedule")
            }
            BoxCard {
                Link("Appearance", "Appearance")
                Link("Personal goals", "Personal")
                Link("Privacy & data", "Privacy")
                Link("Reports", "Review")
            }
            var notificationKey by remember { mutableStateOf("notify") }
            val permission =
                rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                    d.s.set(notificationKey, it)
                }
            val allowed =
                ctx.getSystemService(android.app.NotificationManager::class.java)
                    .areNotificationsEnabled()
            BoxCard {
                listOf(
                        "notify" to "Session countdown",
                        "weekly" to "Weekly report",
                        "monthly" to "Monthly report",
                    )
                    .forEach { (key, title) ->
                        Toggle(title, p.on(key) && allowed) {
                            notificationKey = key
                            if (it && Build.VERSION.SDK_INT >= 33 && !allowed)
                                permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            else d.s.set(key, it)
                        }
                    }
                if (p.on("weekly"))
                    Pick(
                        "Report day",
                        "reportDay",
                        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"),
                        7,
                    )
                if (p.on("weekly") || p.on("monthly"))
                    Field("Report hour · 8 to 21", "reportHour", "20") {
                        (it.toIntOrNull() ?: -1) in 8..21
                    }
                if (!allowed)
                    Action("Notification settings", false) {
                        ctx.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                        )
                    }
                T("Friction  ${BuildConfig.VERSION_NAME}    ·    Offline", 14, muted)
            }
        }
    }
}

@Composable
fun Privacy() {
    val d = data.current
    val ctx = LocalContext.current
    var status by remember { mutableStateOf("") }
    var erase by remember { mutableStateOf("") }
    val export =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
            if (uri != null)
                d.s.scope.launch {
                    status =
                        withContext(Dispatchers.IO) {
                            runCatching {
                                    ctx.contentResolver
                                        .openOutputStream(uri)!!
                                        .bufferedWriter()
                                        .use { out ->
                                            val keys =
                                                listOf(
                                                    "timestamp",
                                                    "package",
                                                    "state",
                                                    "level",
                                                    "solved",
                                                    "errors",
                                                    "minutes",
                                                    "usageMs",
                                                )
                                            val rows =
                                                d.rows.map {
                                                    listOf(
                                                        it.at,
                                                        it.pkg,
                                                        it.state,
                                                        it.level,
                                                        it.solved,
                                                        it.errors,
                                                        it.granted,
                                                        it.used,
                                                    )
                                                }
                                            if (status == "JSON")
                                                out.write(
                                                    JSONArray(
                                                            rows.map {
                                                                JSONObject(keys.zip(it).toMap())
                                                            }
                                                        )
                                                        .toString()
                                                )
                                            else
                                                (listOf(keys) + rows).forEach {
                                                    out.write(it.joinToString(",") + "\n")
                                                }
                                        }
                                    "Saved"
                                }
                                .getOrDefault("Could not save export")
                        }
                }
        }
    BoxCard {
        T(
            "Records stay on this device. Exports include package names and timestamps. Deleting history resets baselines and progress.",
            15,
            muted,
        )
        T("Retention in days · 0 unlimited", 15)
        Choices(listOf("30", "90", "180", "365", "0"), prefs.current["keep"] ?: "0") {
            d.s.set("keep", it)
        }
        listOf("JSON", "CSV").forEach { format ->
            Action("Export $format", false) {
                status = format
                export.launch("friction." + format.lowercase())
            }
        }
        T(status, 14, muted)
        listOf("Delete statistics", "Delete all data").forEach { label ->
            Action(label, false) { erase = label }
        }
    }
    if (erase != "")
        AlertDialog(
            onDismissRequest = { erase = "" },
            title = { T("$erase?") },
            text = { T("This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (erase == "Delete all data")
                            ctx.getSystemService(android.app.ActivityManager::class.java)
                                .clearApplicationUserData()
                        else
                            d.s.scope.launch {
                                d.s.put("active" to "false")
                                withContext(Dispatchers.IO) { d.s.db.clearAllTables() }
                                erase = ""
                            }
                    }
                ) {
                    T("Delete")
                }
            },
            dismissButton = { TextButton(onClick = { erase = "" }) { T("Cancel") } },
        )
}
