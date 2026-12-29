package dev.friction

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch

@Composable
fun Practice(done: () -> Unit) {
    var a by remember { mutableStateOf(Attempt(pkg = "dev.friction")) }
    Challenge(Request(a.pkg, a, message = "Practice · No activity recorded")) { code, _ ->
        when (code) {
            0 -> a = a.copy(solved = 1)
            -1 -> a = a.copy(errors = a.errors + 1)
            else -> done()
        }
    }
}

@Composable
fun Onboarding() {
    val d = data.current
    val p = prefs.current
    val page = if (BuildConfig.BUILD_TYPE == "screenshot") 0 else p.num("step")
    var trial by remember { mutableStateOf(false) }
    if (trial) {
        Practice { trial = false }
        return
    }
    val titles =
        listOf(
            "Think before you scroll.",
            "How often do you open your phone without thinking?",
            "Make distractions harder.",
            "Choose your distractions.",
            "How much friction do you need?",
            "Choose your time.",
            "Make it personal.",
            "Your privacy matters.",
            "You're in control.",
        )
    fun step(value: Int) = d.s.set("step", value)
    BackHandler(page > 0) { step(page - 1) }
    key(page) {
        Column(
            Modifier.safeDrawingPadding().padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T("Friction", 19, mint, true, Modifier.weight(1f))
                T("${page+1}  /  9", 14, muted)
            }
            LinearProgressIndicator(
                progress = { (page + 1) / 9f },
                modifier = Modifier.fillMaxWidth(),
                color = mint,
                trackColor = inset,
            )
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (page == 0) {
                    Spacer(Modifier.height(70.dp))
                    Image(
                        painterResource(R.drawable.mark),
                        null,
                        Modifier.size(202.dp).align(Alignment.CenterHorizontally),
                    )
                }
                T(titles[page], 38, bold = true)
                when (page) {
                    0 -> T("A small pause can change a habit.", 19, muted)
                    1 ->
                        T(
                            "A familiar icon can become a reflex. Pause for a moment before deciding what deserves your time.",
                            19,
                            muted,
                        )
                    2 -> Action("Try a question", false) { trial = true }
                    3 -> Apps()
                    4 -> {
                        Flag("Progressive difficulty", "progressive", true)
                        Pick("Starting level", "level", levels, 1)
                        T(
                            remember(p["level"]) { Generator().next(p.num("level", 1)).label },
                            26,
                            mint,
                            true,
                        )
                    }
                    5 -> {
                        Field("Session minutes", "minutes", "2,5,10,15") { s ->
                            s.split(",").all { (it.trim().toIntOrNull() ?: 0) in 1..180 }
                        }
                        Field("Shared daily minutes · 0 unlimited", "shared", "0") {
                            (it.toIntOrNull() ?: -1) in 0..1440
                        }
                    }
                    6 -> Personal()
                    7 -> {
                        T(stringResource(R.string.disclosure), 18)
                        T(
                            "Notifications are optional for countdowns. No accounts, ads or internet access.",
                            17,
                            muted,
                        )
                    }
                    8 -> {
                        Health()
                        Action("Test a pause", false) { trial = true }
                        T("Your first pause starts now.", 18, mint)
                    }
                }
            }
            if (page < 8)
                Action("Continue") {
                    if (page == 2 && !p.containsKey("apps")) {
                        val installed = d.s.app.launchers().map { it.activityInfo.packageName }
                        val choices =
                            listOf(
                                "com.instagram.android",
                                "com.zhiliaoapp.musically",
                                "com.google.android.youtube",
                                "com.reddit.frontpage",
                            )
                        d.s.set("apps", choices.filter { it in installed }.joinToString(","))
                    }
                    step(page + 1)
                }
            else {
                if (p.on("consent") && p.apps().isNotEmpty())
                    Action("Confirm protection") {
                        d.s.scope.launch { d.s.put("active" to "true", "step" to "9") }
                    }
                Action("Continue without protection", false) { step(9) }
            }
        }
    }
}
