package dev.friction

import java.time.*
import kotlin.random.Random
import kotlinx.coroutines.*

object Gallery {
    @JvmStatic
    fun load(s: Store, theme: String) =
        runBlocking(Dispatchers.IO) {
            val apps =
                listOf(
                    "com.google.android.youtube",
                    "com.android.chrome",
                    "com.google.android.apps.photos",
                    "com.google.android.apps.youtube.music",
                )
            s.put(
                "theme" to theme,
                "step" to "9",
                "name" to "Niko",
                "apps" to apps.joinToString(","),
                "shared" to "90",
                "morning" to "true",
                "night" to "true",
            )
            if (s.dao.list().isEmpty()) {
                val rng = Random(87)
                for (i in 0..12) {
                    val day = LocalDate.now().minusDays(i.toLong())
                    val start = day.atStartOfDay(ZoneId.systemDefault())
                    repeat(if (i == 0) 17 else rng.nextInt(8, 24)) { j ->
                        val time =
                            start
                                .plusMinutes(420 + j * 39L + rng.nextInt(32))
                                .toInstant()
                                .toEpochMilli()
                        val granted = j % 4 == 0
                        s.dao.save(
                            Attempt(
                                pkg = apps[rng.nextInt(4)],
                                at = time,
                                day = day.toString(),
                                number = j + 1,
                                level = minOf(5, j + 1),
                                solved = if (granted) 1 else 0,
                                state = if (granted) "granted" else "declined",
                                granted = if (granted) 10 else 0,
                                used = if (granted) rng.nextLong(110000, 570000) else 0,
                                elapsed = if (granted) rng.nextLong(8000, 52000) else 0,
                            )
                        )
                    }
                }
                listOf(1, 2, 3, 4, 5, 7, 8, 11, 12, 21, 26, 36, 41).forEachIndexed { i, n ->
                    s.dao.earn(Award(n, now() - (13 - i) * 300000L, today, today))
                }
            }
        }
}
