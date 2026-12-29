package dev.friction

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import androidx.work.*
import dagger.hilt.android.HiltAndroidApp
import java.time.*
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

val Long.local
    get() = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault())
val today
    get() = LocalDate.now().toString()

fun now() = System.currentTimeMillis()

val Context.preferences by preferencesDataStore("options")

typealias Options = Map<String, String>

fun Options.num(key: String, default: Int = 0) = get(key)?.toIntOrNull() ?: default

fun Options.on(key: String, default: Boolean = false) = get(key)?.toBoolean() ?: default

fun Options.apps() = get("apps").orEmpty().split(",").filter(String::isNotEmpty).toSet()

fun Options.rule(pkg: String): Options =
    this + filterKeys { it.startsWith("$pkg/") }.mapKeys { it.key.substringAfter('/') }

fun Options.durations() =
    (get("minutes") ?: "2,5,10,15")
        .split(",")
        .mapNotNull { it.trim().toIntOrNull() }
        .filter { it in 1..num("maxTime", 15) }
        .distinct()
        .sorted()

fun Options.shield(time: ZonedDateTime = ZonedDateTime.now()): Int {
    val minute = time.hour * 60 + time.minute
    val wake = get("wake")?.toLongOrNull() ?: 0L
    val morning =
        if (on("fixedMorning")) inside(minute, num("wakeStart", 240), num("wakeEnd", 600))
        else time.toInstant().toEpochMilli() - wake in 0 until num("morningLength", 60) * 60000L
    val night = inside(minute, num("start", 1320), num("end", 300))
    return maxOf(
        if (on("morning") && morning) num("am", 2) else 0,
        if (on("night") && night) num("pm", 2) else 0,
    )
}

@Entity(indices = [Index("day"), Index("pkg", "state")])
data class Attempt(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val pkg: String,
    val at: Long = now(),
    val day: String = today,
    val number: Int = 1,
    val level: Int = 1,
    val needed: Int = 1,
    val solved: Int = 0,
    val errors: Int = 0,
    val state: String = "pending",
    val granted: Int = 0,
    val used: Long = 0,
    val extra: Boolean = false,
    val elapsed: Long = 0,
    val authorized: Long = 0,
)

@Entity
data class Day(
    @PrimaryKey val date: String = today,
    val packages: String,
    val zone: String = ZoneId.systemDefault().id,
    val start: Long = now(),
    val through: Long = start,
    val valid: Boolean = true,
    val budgets: Boolean = false,
    val within: Boolean = true,
    val wake: Long = 0,
    val nightStart: Int = -1,
    val nightEnd: Int = -1,
)

@Entity
data class Award(
    @PrimaryKey val number: Int,
    val at: Long = now(),
    val from: String,
    val until: String,
)

@Dao
abstract class Journal {
    @Query("SELECT * FROM Attempt ORDER BY at") abstract fun attempts(): Flow<List<Attempt>>

    @Query("SELECT * FROM Day ORDER BY date") abstract fun days(): Flow<List<Day>>

    @Query("SELECT * FROM Award ORDER BY at") abstract fun awards(): Flow<List<Award>>

    @Query("SELECT * FROM Attempt WHERE day=:day ORDER BY at")
    abstract suspend fun list(day: String = today): List<Attempt>

    @Query("SELECT * FROM Day WHERE date=:date") abstract suspend fun day(date: String): Day?

    @Query("SELECT * FROM Attempt WHERE id=:id") abstract suspend fun get(id: String): Attempt?

    @Upsert abstract suspend fun save(a: Attempt)

    @Upsert abstract suspend fun record(d: Day)

    @Insert(onConflict = OnConflictStrategy.IGNORE) abstract suspend fun earn(a: Award)

    @Query("DELETE FROM Attempt WHERE day<:date AND state!='pending'")
    abstract suspend fun trim(date: String)

    @Query("DELETE FROM Day WHERE date<:date") abstract suspend fun trimDays(date: String)

    @Query("UPDATE Attempt SET state='interrupted' WHERE state='pending' AND pkg=:pkg")
    abstract suspend fun invalidate(pkg: String)

    @Query("SELECT * FROM Attempt WHERE pkg=:pkg AND state='pending' LIMIT 1")
    abstract suspend fun pending(pkg: String): Attempt?

    @Transaction
    open suspend fun open(pkg: String, p: Options, extra: Boolean = false): Attempt {
        val rule = p.rule(pkg)
        val old = pending(pkg)
        val date = today
        val index = old?.number ?: (list(date).count { !p.on("individual") || it.pkg == pkg } + 1)
        val d =
            demand(
                index,
                rule.on("progressive", true),
                rule.num("level", 1),
                maxOf(rule.num("cap", 5), rule.num("level", 1)),
                rule.num("questions", 1),
                rule.shield().coerceAtMost(3),
            )
        val next =
            old?.copy(level = maxOf(old.level, d.level), needed = maxOf(old.needed, d.count))
                ?: Attempt(
                    pkg = pkg,
                    day = date,
                    number = index,
                    level = d.level,
                    needed = d.count,
                    extra = extra,
                )
        save(next)
        return next
    }
}

@Database(entities = [Attempt::class, Day::class, Award::class], version = 1)
abstract class Local : RoomDatabase() {
    abstract fun journal(): Journal
}

@Singleton
class Store @Inject constructor(val app: Application) {
    val db = Room.databaseBuilder(app, Local::class.java, "friction.db").build()
    val dao = db.journal()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val options =
        app.preferences.data
            .map { p -> p.asMap().mapKeys { it.key.name }.mapValues { it.value.toString() } }
            .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    suspend fun put(vararg values: Pair<String, String>) {
        app.preferences.edit { p -> values.forEach { (k, v) -> p[stringPreferencesKey(k)] = v } }
    }

    fun set(key: String, value: Any) {
        scope.launch { put(key to value.toString()) }
    }

    val connected = MutableStateFlow(false)
    val last = MutableStateFlow(0L)
    val request = MutableStateFlow<Request?>(null)
    var monitor: Monitor? = null

    suspend fun reconcile() {
        val rows = dao.attempts().first()
        val days = dao.days().first()
        val earned = dao.awards().first().map { it.number }
        withContext(Dispatchers.Default) {
            evaluate(rows, days).filter { it.number !in earned }.forEach { dao.earn(it) }
        }
        val keep = options.value.num("keep")
        if (keep > 0) {
            val date = LocalDate.now().minusDays(keep.toLong()).toString()
            dao.trim(date)
            dao.trimDays(date)
        }
    }
}

@HiltAndroidApp
class Friction : Application() {
    @Inject lateinit var store: Store

    override fun onCreate() {
        super.onCreate()
        WorkManager.getInstance(this)
            .enqueueUniquePeriodicWork(
                "review",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<Review>(1, TimeUnit.HOURS).build(),
            )
    }
}

class Review(val context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val s = (context.applicationContext as Friction).store
        s.app.preferences.data.first()
        s.reconcile()
        refresh(s)
        notifyReports(s)
        return Result.success()
    }
}

fun Options.limit(): Int {
    val r = this
    val weekend = LocalDate.now().dayOfWeek.value > 5
    return r.num(
        "day${LocalDate.now().dayOfWeek.value}",
        if (weekend) r.num("weekend", r.num("budget")) else r.num("budget"),
    )
}

fun List<Attempt>.remaining(pkg: String, p: Options): Long {
    val limit = p.rule(pkg).limit()
    fun left(minutes: Int, rows: List<Attempt>) =
        if (minutes <= 0) Long.MAX_VALUE
        else (minutes * 60000L - rows.sumOf { it.used }).coerceAtLeast(0)
    return minOf(left(limit, filter { it.pkg == pkg }), left(p.num("shared"), this))
}
