package dev.friction

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.core.graphics.drawable.toBitmap

val prefs = compositionLocalOf<Options> { emptyMap() }
val ink
    @Composable get() = MaterialTheme.colorScheme.onBackground
val mint
    @Composable get() = MaterialTheme.colorScheme.primary
val muted
    @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val panel
    @Composable get() = MaterialTheme.colorScheme.surface
val inset
    @Composable get() = MaterialTheme.colorScheme.surfaceVariant
val round = RoundedCornerShape(26.dp)
val accents = listOf("Emerald", "Ocean", "Indigo", "Lavender", "Amber", "Graphite")

@Composable
fun Theme(p: Options, content: @Composable () -> Unit) {
    val dark =
        when (p["theme"]) {
            "Light" -> false
            "System" -> isSystemInDarkTheme()
            else -> true
        }
    val i = accents.indexOf(p["accent"]).coerceAtLeast(0)
    val color =
        Color(
            android.graphics.Color.parseColor(
                "#" +
                    (if (dark) listOf("4ADE9A", "68CAFF", "A4AFFF", "D1A8FF", "FFCB68", "E3E4EA")
                    else listOf("087C54", "00659D", "4246B6", "7945A2", "915700", "38404D"))[i]
            )
        )
    val scheme =
        if (dark)
            darkColorScheme(
                primary = color,
                onPrimary = Color.Black,
                background = if (p["theme"] == "Dark") Color(0xff101011) else Color.Black,
                surface = Color(0xff1C1C1E),
                surfaceVariant = Color(0xff2C2C2E),
                onBackground = Color.White,
                onSurface = Color.White,
                onSurfaceVariant = Color(0xffABABAF),
            )
        else
            lightColorScheme(
                primary = color,
                onPrimary = Color.White,
                background = Color(0xffF7F7F5),
                surface = Color.White,
                surfaceVariant = Color(0xffF0F0EE),
                onBackground = Color(0xff171717),
                onSurface = Color(0xff171717),
                onSurfaceVariant = Color(0xff67676A),
            )
    CompositionLocalProvider(prefs provides p) {
        MaterialTheme(colorScheme = scheme) {
            Surface(color = scheme.background, modifier = Modifier.fillMaxSize()) { content() }
        }
    }
}

@Composable
fun T(
    s: String,
    size: Int = 16,
    color: Color = ink,
    bold: Boolean = false,
    m: Modifier = Modifier,
    center: Boolean = false,
) {
    val ctx = LocalContext.current
    val id = remember(s) { translations[s] }
    Text(
        if (id != null) ctx.getString(id) else s,
        m,
        color,
        fontSize = size.sp,
        lineHeight = (size * 1.22).sp,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        letterSpacing = if (size >= 30) (-0.9).sp else 0.sp,
        style = TextStyle(fontFeatureSettings = "tnum"),
        textAlign = if (center) TextAlign.Center else TextAlign.Start,
    )
}

@Composable
fun BoxCard(m: Modifier = Modifier, body: @Composable ColumnScope.() -> Unit) {
    Column(
        m.fillMaxWidth().clip(round).background(panel).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = body,
    )
}

@Composable
fun Action(label: String, primary: Boolean = true, m: Modifier = Modifier, click: () -> Unit) {
    Surface(
        onClick = click,
        shape = RoundedCornerShape(19.dp),
        modifier = m.fillMaxWidth().heightIn(min = 56.dp),
        color = if (primary) mint else inset,
    ) {
        Box(Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
            T(
                label,
                16,
                if (primary) MaterialTheme.colorScheme.onPrimary else ink,
                true,
                center = true,
            )
        }
    }
}

@Composable
fun Choices(items: List<String>, selected: String, set: (String) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items.forEach { item ->
            val hit = item == selected
            Box(
                Modifier.heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(if (hit) mint.copy(.15f) else panel)
                    .clickable { set(item) }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                T(item, 15, if (hit) mint else muted, hit)
            }
        }
    }
}

@Composable
fun AppIcon(pkg: String, size: Int = 48) {
    val ctx = LocalContext.current
    val pic =
        remember(pkg) {
            runCatching {
                    ctx.packageManager.getApplicationIcon(pkg).toBitmap(144, 144).asImageBitmap()
                }
                .getOrNull()
        }
    if (pic != null) Image(pic, null, Modifier.size(size.dp).clip(CircleShape))
    else
        Box(
            Modifier.size(size.dp).clip(CircleShape).background(mint.copy(.15f)),
            contentAlignment = Alignment.Center,
        ) {
            T(pkg.take(1).uppercase(), 21, mint, true)
        }
}

fun android.content.Context.title(pkg: String) = runCatching {
    packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
}.getOrDefault(pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() })

val levels = listOf("Easy", "Moderate", "Challenging", "Advanced", "Expert")

fun duration(ms: Long) =
    when {
        ms < 1000 -> "0m"
        ms < 60000 -> "${ms/1000}s"
        ms < 3600000 -> "${ms/60000}m"
        else -> "${ms/3600000}h ${ms/60000%60}m"
    }
