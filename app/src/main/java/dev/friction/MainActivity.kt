package dev.friction

import android.content.*
import android.os.*
import androidx.activity.*
import androidx.activity.compose.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.*
import androidx.navigation.compose.*
import java.time.*
import java.time.format.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class Data(
    val s: Store,
    val rows: List<Attempt>,
    val days: List<Day>,
    val wins: List<Award>,
    val live: Boolean,
    val go: (String) -> Unit,
) {
    val current = rows.filter { it.day == today }
    val stopped = current.count { it.state == "declined" }
    val granted = current.count { it.state == "granted" }
}

val data = staticCompositionLocalOf<Data> { error("No journal") }
val routes = listOf("Home", "Apps", "Insights", "Achievements", "Settings")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val s = (application as Friction).store
        val demo = BuildConfig.BUILD_TYPE == "screenshot"
        val initial =
            if (demo) intent.getStringExtra("page") ?: "Home"
            else if (intent.getBooleanExtra("review", false)) "Review" else "Home"
        if (demo) window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            var ready by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                preferences.data.first()
                if (demo)
                    Class.forName("dev.friction.Gallery")
                        .getMethod("load", Store::class.java, String::class.java)
                        .invoke(null, s, intent.getStringExtra("theme") ?: "OLED")
                s.options.first { it.isNotEmpty() || !demo }
                ready = true
                s.reconcile()
            }
            val p by s.options.collectAsStateWithLifecycle()
            val rows by s.dao.attempts().collectAsStateWithLifecycle(emptyList())
            val days by s.dao.days().collectAsStateWithLifecycle(emptyList())
            val wins by s.dao.awards().collectAsStateWithLifecycle(emptyList())
            val service by s.connected.collectAsStateWithLifecycle()
            val nav = rememberNavController()
            val stack by nav.currentBackStackEntryAsState()
            val page = stack?.destination?.route ?: initial
            val scope = rememberCoroutineScope()
            val scroll = remember(page) { ScrollState(0) }
            val go: (String) -> Unit = { target ->
                if (target == page) scope.launch { scroll.animateScrollTo(0) }
                else
                    nav.navigate(target) {
                        if (target in routes) popUpTo("Home") { saveState = true }
                        launchSingleTop = true
                        restoreState = target in routes
                    }
            }
            Theme(p) {
                val dark = MaterialTheme.colorScheme.background.luminance() < .5
                SideEffect {
                    androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                        .apply {
                            isAppearanceLightStatusBars = !dark
                            isAppearanceLightNavigationBars = !dark
                        }
                }
                CompositionLocalProvider(
                    data provides
                        Data(
                            s,
                            rows,
                            days,
                            wins,
                            service && p.on("active") && p.on("consent") && p.apps().isNotEmpty(),
                            go,
                        )
                ) {
                    if (ready)
                        when {
                            initial == "Challenge" || initial == "Sessions" ->
                                Challenge(
                                    Request(
                                        "com.google.android.youtube",
                                        Attempt(
                                            pkg = "com.google.android.youtube",
                                            number = 4,
                                            level = 4,
                                            solved = if (initial == "Sessions") 1 else 0,
                                        ),
                                    )
                                ) { _, _ ->
                                    finish()
                                }
                            p.num("step") < 9 || initial == "Welcome" -> Onboarding()
                            else ->
                                Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                                    NavHost(nav, initial) {
                                        (routes +
                                                listOf(
                                                    "Protection",
                                                    "Schedule",
                                                    "Privacy",
                                                    "Health",
                                                    "Review",
                                                    "Personal",
                                                    "Appearance",
                                                    "Practice",
                                                ))
                                            .forEach { route ->
                                                composable(route) {
                                                    if (route == "Practice")
                                                        Practice { nav.popBackStack() }
                                                    else
                                                        Box(
                                                            Modifier.fillMaxSize(),
                                                            contentAlignment = Alignment.TopCenter,
                                                        ) {
                                                            Column(
                                                                Modifier.widthIn(max = 700.dp)
                                                                    .fillMaxHeight()
                                                                    .verticalScroll(scroll)
                                                                    .padding(20.dp)
                                                                    .padding(bottom = 104.dp),
                                                                verticalArrangement =
                                                                    Arrangement.spacedBy(16.dp),
                                                            ) {
                                                                if (route !in routes)
                                                                    TextButton(
                                                                        onClick = {
                                                                            nav.popBackStack()
                                                                        }
                                                                    ) {
                                                                        T("‹  Back", 17, mint)
                                                                    }
                                                                if (
                                                                    route != "Home" &&
                                                                        route != "Review"
                                                                )
                                                                    T(
                                                                        if (route == "Review")
                                                                            "Your week in review."
                                                                        else route,
                                                                        35,
                                                                        bold = true,
                                                                    )
                                                                when (route) {
                                                                    "Home" -> Home()
                                                                    "Apps" -> Apps()
                                                                    "Insights" -> Insights()
                                                                    "Achievements" -> Achievements()
                                                                    "Review" -> Reports()
                                                                    else -> Settings(route)
                                                                }
                                                            }
                                                        }
                                                }
                                            }
                                    }
                                    if (page in routes)
                                        Navigation(page, Modifier.align(Alignment.BottomCenter))
                                }
                        }
                }
            }
        }
    }
}

@Composable
fun Navigation(page: String, m: Modifier) {
    val d = data.current
    Row(
        m.padding(16.dp)
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .shadow(10.dp, CircleShape)
            .background(panel.copy(if (prefs.current.on("opaque")) 1f else .97f), CircleShape)
            .padding(6.dp)
    ) {
        routes.forEachIndexed { i, label ->
            val selected = label == page
            val color = if (selected) mint else muted
            Column(
                Modifier.weight(1f)
                    .clip(CircleShape)
                    .background(if (selected) color.copy(.12f) else Color.Transparent)
                    .clickable { d.go(label) }
                    .padding(vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Canvas(Modifier.size(24.dp)) {
                    scale(size.width / 24, Offset.Zero) {
                        val pen = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        fun line(x: Int, y: Int, u: Int, v: Int) =
                            drawLine(
                                color,
                                Offset(x.toFloat(), y.toFloat()),
                                Offset(u.toFloat(), v.toFloat()),
                                1.9f,
                                StrokeCap.Round,
                            )
                        when (i) {
                            0 ->
                                drawPath(
                                    Path().apply {
                                        moveTo(3f, 10f)
                                        lineTo(12f, 2f)
                                        lineTo(21f, 10f)
                                        lineTo(21f, 21f)
                                        lineTo(15f, 21f)
                                        lineTo(15f, 14f)
                                        lineTo(9f, 14f)
                                        lineTo(9f, 21f)
                                        lineTo(3f, 21f)
                                        close()
                                    },
                                    color,
                                    style = pen,
                                )
                            1 ->
                                repeat(4) {
                                    drawRoundRect(
                                        color,
                                        Offset(3f + it % 2 * 11, 3f + it / 2 * 11),
                                        Size(7f, 7f),
                                        CornerRadius(2f),
                                        style = pen,
                                    )
                                }
                            2 -> {
                                line(4, 20, 4, 13)
                                line(10, 20, 10, 4)
                                line(16, 20, 16, 10)
                                line(22, 20, 22, 7)
                            }
                            3 -> {
                                drawCircle(color, 7f, Offset(12f, 9f), style = pen)
                                line(8, 15, 7, 22)
                                line(7, 22, 12, 19)
                                line(12, 19, 17, 22)
                                line(17, 22, 16, 15)
                            }
                            4 ->
                                repeat(3) {
                                    val y = 5 + 7 * it
                                    line(2, y, 22, y)
                                    drawCircle(
                                        color,
                                        3f,
                                        Offset(if (it == 1) 15f else 8f, y.toFloat()),
                                    )
                                }
                        }
                    }
                }
                T(if (i == 3) "Awards" else label, 11, color, selected)
            }
        }
    }
}

@Composable
fun Home() {
    val d = data.current
    val p = prefs.current
    val time = LocalDateTime.now()
    val name = p["name"].orEmpty()
    val hello =
        when (time.hour) {
            in 4..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good evening"
        }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        T(time.format(DateTimeFormatter.ofPattern("EEEE, MMMM d")), 15, muted)
        T(hello + if (name.isBlank()) "." else ",\n$name.", 34, bold = true)
    }
    if (!d.live)
        BoxCard(Modifier.clickable { d.go("Health") }) {
            T("Protection is off   ›", 17, mint, true)
        }
    val n = d.stopped + d.granted
    BoxCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                T(d.stopped.toString(), 68, bold = true)
                T("Times you chose to stop today", 16, muted)
            }
            Ring(d.stopped, n, 110)
        }
        HorizontalDivider(color = inset)
        Row {
            listOf(
                    "Attempts" to d.current.size.toString(),
                    "Sessions" to d.granted.toString(),
                    "Usage" to usage(d.current, d.live),
                )
                .forEach { (label, value) ->
                    Column(Modifier.weight(1f)) {
                        T(value, 22, bold = true)
                        T(label, 14, muted)
                    }
                }
        }
    }
    ActivityChart(d.current)
    if (p.apps().isNotEmpty()) {
        T("Protected apps", 21, bold = true)
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            p.apps().forEach { pkg ->
                Column(
                    Modifier.width(120.dp)
                        .clip(round)
                        .background(panel)
                        .clickable { d.go("Apps") }
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    AppIcon(pkg)
                    T(LocalContext.current.title(pkg), 14, bold = true, center = true)
                    T(usage(d.current.filter { it.pkg == pkg }, d.live), 14, muted)
                    val left = d.current.remaining(pkg, p)
                    if (left < Long.MAX_VALUE) T("${duration(left)} left", 13, mint)
                }
            }
        }
    }
    val most = d.current.groupBy { it.at.local.hour }.maxByOrNull { it.value.size }
    if (most != null && most.value.size >= 3)
        T("${most.value.size} openings between ${most.key}:00 and ${most.key+1}:00.", 17, muted)
    BoxCard {
        Link("Protection", "Protection")
        Link("Morning & Night Shield", "Schedule")
    }
    d.wins.lastOrNull()?.let { Featured(it.number, it) }
    T("Your attention belongs to you.", 16, muted)
}

@Composable
fun Ring(n: Int, total: Int, size: Int) {
    val c = mint
    val bg = inset
    Box(contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size.dp).padding(6.dp)) {
            val stroke = Stroke(11.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(bg, style = stroke)
            if (total > 0) drawArc(c, -90f, 360f * n / total, false, style = stroke)
        }
        T(if (total == 0) "—" else "${100*n/total}%", 19, bold = true)
    }
}

fun usage(rows: List<Attempt>, live: Boolean) =
    if (rows.none { it.used > 0 } && !live) "—" else duration(rows.sumOf { it.used })
