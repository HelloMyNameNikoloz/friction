package dev.friction

import android.os.*
import android.view.WindowManager
import androidx.activity.*
import androidx.activity.compose.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.*
import kotlinx.coroutines.delay

class Gate : ComponentActivity() {
    private val generation = mutableIntStateOf(0)

    override fun onPause() {
        generation.intValue++
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = (application as Friction).store
        setContent {
            val p by store.options.collectAsStateWithLifecycle()
            val r by store.request.collectAsStateWithLifecycle()
            Theme(p) {
                val active = r
                if (active == null) LaunchedEffect(Unit) { finishAndRemoveTask() }
                else
                    key(active.attempt?.id, generation.intValue) {
                        Challenge(active) { action, ms ->
                            if (action == -2) {
                                startActivity(
                                    android.content
                                        .Intent(android.content.Intent.ACTION_MAIN)
                                        .addCategory(android.content.Intent.CATEGORY_HOME)
                                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                            store.monitor?.respond(active, action, ms)
                        }
                    }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Challenge(r: Request, send: (Int, Long) -> Unit) {
    val a = r.attempt
    val p = prefs.current.rule(r.pkg)
    val ctx = LocalContext.current
    val name = ctx.title(r.pkg)
    val view = LocalView.current
    fun feedback(code: Int = 1) {
        if (p.on("haptics", true)) view.performHapticFeedback(code)
    }
    val gen = remember { Generator() }
    val current = remember(a?.errors, a?.solved) { gen.next(a?.level ?: 1) }
    var answer by remember(current) { mutableStateOf("") }
    var sent by remember(current) { mutableStateOf(false) }
    val started = remember(current) { SystemClock.elapsedRealtime() }
    val shake = remember { Animatable(0f) }
    var wait by remember { mutableIntStateOf(0) }
    var mirror by remember { mutableStateOf(p.on("mirror") && a != null && a.solved == 0) }
    LaunchedEffect(current) {
        if (a != null && a.errors > 0 && a.errors % 3 == 0) wait = p.num("cooldown")
        if ((a?.errors ?: 0) > 0 && !p.on("motion")) {
            shake.animateTo(7f, tween(60))
            shake.animateTo(0f, spring(.3f))
        }
        while (wait > 0) {
            delay(1000)
            wait--
        }
    }
    BackHandler { send(-2, 0) }
    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 460.dp).verticalScroll(rememberScrollState()).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AppIcon(r.pkg)
                Column {
                    T(name, 20, bold = true)
                    if (a != null) T("${levels[a.level-1]}  ·  Attempt ${a.number}", 14, muted)
                }
            }
            Spacer(Modifier.height(6.dp))
            if (a == null) {
                T(r.reason, 32, bold = true, center = true)
                if (r.reason.startsWith("Your time")) Action("Request more time") { send(-3, 0) }
            } else if (mirror) {
                val store = ctx.applicationContext as Friction
                val rows by store.store.dao.attempts().collectAsStateWithLifecycle(emptyList())
                T("Time Mirror", 30, bold = true)
                listOf(1L, 7L, 30L).forEach { n ->
                    val list = rows.filter {
                        it.pkg == a.pkg &&
                            it.day >= java.time.LocalDate.now().minusDays(n - 1).toString()
                    }
                    T(
                        "$n d   ·   " +
                            if (list.isEmpty()) "—" else duration(list.sumOf { it.used }),
                        23,
                    )
                }
                T("Would you like to spend more time here?", 16, muted, center = true)
                Action("Continue to challenge") { mirror = false }
            } else if (a.solved >= a.needed) {
                T("How much time do you need?", 34, bold = true, center = true)
                T("Be intentional with your time.", 16, muted)
                if (r.left < Long.MAX_VALUE) T("${duration(r.left)} left", 16, mint)
                p.durations()
                    .filter { it * 60000L <= r.left }
                    .chunked(2)
                    .forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            pair.forEach { n ->
                                Action("$n min", false, Modifier.weight(1f).heightIn(min = 92.dp)) {
                                    feedback()
                                    send(n, 0)
                                }
                            }
                        }
                    }
            } else {
                T(
                    r.message.ifBlank { "Do you really want to open $name?" },
                    16,
                    muted,
                    center = true,
                )
                if (a.needed > 1) T("${a.solved+1} of ${a.needed}", 15, mint, true)
                T(
                    current.label,
                    if (current.label.length > 14) 30 else 44,
                    bold = true,
                    center = true,
                )
                T(
                    if (wait > 0) "$wait s" else answer.ifEmpty { "│" },
                    38,
                    mint,
                    true,
                    Modifier.offset(x = shake.value.dp),
                )
                listOf("123", "456", "789", "⌫0✓").forEach { keys ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        keys.forEach { key ->
                            val label =
                                when (key) {
                                    '⌫' -> "Backspace"
                                    '✓' -> "Confirm"
                                    else -> key.toString()
                                }
                            Box(
                                Modifier.size(74.dp)
                                    .clip(CircleShape)
                                    .background(if (key == '✓') mint else panel)
                                    .semantics {
                                        contentDescription = label
                                        role = Role.Button
                                    }
                                    .combinedClickable(
                                        onLongClick =
                                            if (key == '⌫') {
                                                { answer = "" }
                                            } else null
                                    ) {
                                        if (!sent && wait == 0)
                                            when (key) {
                                                '⌫' -> {
                                                    answer = answer.dropLast(1)
                                                    feedback()
                                                }
                                                '✓' ->
                                                    if (answer.isNotEmpty()) {
                                                        sent = true
                                                        val ok =
                                                            answer.toIntOrNull() == current.value
                                                        feedback(if (ok) 16 else 17)
                                                        send(
                                                            if (ok) 0 else -1,
                                                            SystemClock.elapsedRealtime() - started,
                                                        )
                                                    }
                                                else ->
                                                    if (answer.length < 7) {
                                                        answer += key
                                                        feedback()
                                                    }
                                            }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                T(
                                    key.toString(),
                                    27,
                                    if (key == '✓') MaterialTheme.colorScheme.onPrimary else ink,
                                )
                            }
                        }
                    }
                }
            }
            TextButton(onClick = { send(-2, 0) }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                T(
                    if (r.reason.startsWith("Your time")) "Finish session"
                    else "I've changed my mind",
                    17,
                    mint,
                    true,
                )
            }
        }
    }
}
