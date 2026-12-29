package app.rainisland.island.service

import android.content.Context
import android.os.PowerManager
import app.rainisland.island.EventKind
import app.rainisland.island.Extra
import app.rainisland.island.IslandEvent
import app.rainisland.island.IslandState
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/** What you follow. Typed into the app and kept on the phone, never in the repo or the APK. */
data class ScoreSettings(
    val key: String,
    val team: String,
    /** Your own free PandaScore token, for Counter-Strike. */
    val esportsKey: String = "",
    val esportsTeam: String = "",
) {
    companion object {
        private fun prefs(ctx: Context) = ctx.getSharedPreferences("scores", Context.MODE_PRIVATE)
        fun load(ctx: Context) = prefs(ctx).run {
            ScoreSettings(
                getString("key", "").orEmpty(), getString("team", "").orEmpty(),
                getString("esports_key", "").orEmpty(), getString("esports_team", "").orEmpty(),
            )
        }
        /** Goes up with every save, so the watcher checks right away. */
        internal val saves = MutableStateFlow(0)

        fun save(ctx: Context, s: ScoreSettings) {
            prefs(ctx).edit()
                .putString("key", s.key.trim()).putString("team", s.team.trim())
                .putString("esports_key", s.esportsKey.trim()).putString("esports_team", s.esportsTeam.trim())
                .apply()
            saves.update { it + 1 }
        }
    }
}

/**
 * Follows one team through football-data.org. The island's service already stays
 * alive, so this needs no service of its own. It asks once a minute during a
 * match and every 15 minutes otherwise, and only while the screen is on.
 */
internal class ScoreWatcher(private val ctx: Context, private val scope: CoroutineScope) {
    private var nextId = 4_000_000L
    private var shownKey: String? = null
    private var lastGood = 0L

    fun start() = scope.launch {
        val power = ctx.getSystemService(PowerManager::class.java)
        while (isActive) {
            val seen = ScoreSettings.saves.value
            val s = ScoreSettings.load(ctx)
            var wait = IdleMs
            if (s.key.isNotEmpty() && s.team.isNotEmpty() && power.isInteractive) {
                val result = withContext(Dispatchers.IO) { runCatching { fetch(s) } }
                result.onSuccess { lastGood = System.currentTimeMillis(); publish(it) }
                // An old score is worse than none, so it leaves after five failed minutes.
                if (result.isFailure && System.currentTimeMillis() - lastGood > StaleMs) publish(null)
                if (shownKey != null) wait = LiveMs
            } else if (shownKey != null) {
                wait = LiveMs
            }
            withTimeoutOrNull(wait) { ScoreSettings.saves.first { it != seen } }
        }
    }

    private fun fetch(s: ScoreSettings): Extra.Match? {
        val c = URL("https://api.football-data.org/v4/matches").openConnection() as HttpURLConnection
        c.setRequestProperty("X-Auth-Token", s.key)
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        try {
            check(c.responseCode == 200) { "Score service answered ${c.responseCode}" }
            val matches = JSONObject(c.inputStream.bufferedReader().readText()).getJSONArray("matches")
            return (0 until matches.length()).map(matches::getJSONObject).firstOrNull { m ->
                m.getString("status") in setOf("IN_PLAY", "PAUSED") &&
                    listOf("homeTeam", "awayTeam").any { name(m, it).contains(s.team, ignoreCase = true) }
            }?.let { m ->
                val goals = m.getJSONObject("score").getJSONObject("fullTime")
                // No score yet in the answer: show nothing rather than a made-up 0 – 0.
                if (goals.isNull("home") || goals.isNull("away")) return null
                Extra.Match(
                    home = name(m, "homeTeam"), away = name(m, "awayTeam"),
                    homeGoals = goals.optInt("home"), awayGoals = goals.optInt("away"),
                    clock = if (m.getString("status") == "PAUSED") "Half-time" else m.optInt("minute").let { if (it > 0) "$it'" else "Live" },
                )
            }
        } finally {
            c.disconnect()
        }
    }

    private fun name(m: JSONObject, side: String): String =
        m.getJSONObject(side).let { t -> t.optString("shortName").ifEmpty { t.optString("name") } }

    private fun publish(m: Extra.Match?) {
        val key = m?.let { "match:${it.home}:${it.away}" }
        shownKey?.takeIf { it != key }?.let(IslandState::remove)
        shownKey = key
        if (m == null || key == null) return
        IslandState.show(
            IslandEvent(
                id = nextId++, kind = EventKind.Match,
                label = "${m.homeGoals} – ${m.awayGoals}", detail = m.clock,
                title = "${m.home} ${m.homeGoals} – ${m.awayGoals} ${m.away}", text = "",
                glyph = m.home.take(1), accent = 0xFF5FD38A, live = true, key = key, extra = m,
            ),
        )
    }

    private companion object {
        const val LiveMs = 60_000L
        const val IdleMs = 15 * 60_000L
        const val StaleMs = 5 * 60_000L
    }
}
