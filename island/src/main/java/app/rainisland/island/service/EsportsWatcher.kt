package app.rainisland.island.service

import android.content.Context
import android.os.PowerManager
import app.rainisland.island.EventKind
import app.rainisland.island.Extra
import app.rainisland.island.IslandEvent
import app.rainisland.island.IslandState
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

/**
 * Follows one Counter-Strike team through PandaScore's free plan. The free plan
 * has no round-by-round scores, so the island shows that the match is live and
 * how many maps each side has won, when PandaScore says so. Same rhythm as
 * football: every minute while a match is on, every 15 minutes otherwise, and
 * only while the screen is on.
 */
internal class EsportsWatcher(private val ctx: Context, private val scope: CoroutineScope) {
    private var nextId = 5_000_000L
    private var shownKey: String? = null
    private var lastGood = 0L

    fun start() = scope.launch {
        val power = ctx.getSystemService(PowerManager::class.java)
        while (isActive) {
            val seen = ScoreSettings.saves.value
            val s = ScoreSettings.load(ctx)
            var wait = IdleMs
            if (s.esportsKey.isNotEmpty() && s.esportsTeam.isNotEmpty() && power.isInteractive) {
                val result = withContext(Dispatchers.IO) { runCatching { fetch(s) } }
                result.onSuccess { lastGood = System.currentTimeMillis(); publish(it) }
                if (result.isFailure && System.currentTimeMillis() - lastGood > StaleMs) publish(null)
                if (shownKey != null) wait = LiveMs
            } else if (shownKey != null) {
                publish(null)
            }
            withTimeoutOrNull(wait) { ScoreSettings.saves.first { it != seen } }
        }
    }

    /** The followed team's running CS match, if there is one. */
    private fun fetch(s: ScoreSettings): Extra.Match? {
        val token = URLEncoder.encode(s.esportsKey, "UTF-8")
        val c = URL("https://api.pandascore.co/csgo/matches/running?token=$token").openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        try {
            check(c.responseCode == 200) { "PandaScore answered ${c.responseCode}" }
            val matches = JSONArray(c.inputStream.bufferedReader().readText())
            val m = (0 until matches.length()).map(matches::getJSONObject).firstOrNull { m ->
                teams(m).any { (name, acronym) ->
                    name.contains(s.esportsTeam, ignoreCase = true) || acronym.equals(s.esportsTeam, ignoreCase = true)
                }
            } ?: return null
            val sides = teams(m)
            if (sides.size < 2) return null
            val ids = opponentIds(m)
            val maps = mapsWon(m, ids)
            return Extra.Match(
                home = sides[0].first, away = sides[1].first,
                homeGoals = maps?.first, awayGoals = maps?.second,
                clock = mapLabel(m),
            )
        } finally {
            c.disconnect()
        }
    }

    /** Name and short name of each side, in PandaScore's order. */
    private fun teams(m: JSONObject): List<Pair<String, String>> {
        val list = m.optJSONArray("opponents") ?: return emptyList()
        return (0 until list.length()).mapNotNull { i ->
            list.optJSONObject(i)?.optJSONObject("opponent")?.let { o ->
                o.optString("name") to o.optString("acronym")
            }
        }
    }

    private fun opponentIds(m: JSONObject): List<Long> {
        val list = m.optJSONArray("opponents") ?: return emptyList()
        return (0 until list.length()).mapNotNull { i -> list.optJSONObject(i)?.optJSONObject("opponent")?.optLong("id") }
    }

    /** Maps won per side, only when PandaScore gives both. Otherwise null, never a guess. */
    private fun mapsWon(m: JSONObject, ids: List<Long>): Pair<Int, Int>? {
        val results = m.optJSONArray("results") ?: return null
        if (ids.size < 2) return null
        val byTeam = (0 until results.length()).mapNotNull { results.optJSONObject(it) }
            .filter { it.has("team_id") && it.has("score") && !it.isNull("score") }
            .associate { it.getLong("team_id") to it.getInt("score") }
        val a = byTeam[ids[0]] ?: return null
        val b = byTeam[ids[1]] ?: return null
        return a to b
    }

    /** "Map 2 of 3" when PandaScore says which map is on; otherwise just "Live". */
    private fun mapLabel(m: JSONObject): String {
        val games = m.optJSONArray("games") ?: return "Live"
        val total = m.optInt("number_of_games", 0)
        val running = (0 until games.length()).indexOfFirst { games.optJSONObject(it)?.optString("status") == "running" }
        return if (running >= 0 && total > 0) "Map ${running + 1} of $total" else "Live"
    }

    private fun publish(m: Extra.Match?) {
        val key = m?.let { "cs:${it.home}:${it.away}" }
        shownKey?.takeIf { it != key }?.let(IslandState::remove)
        shownKey = key
        if (m == null || key == null) return
        val score = if (m.homeGoals != null && m.awayGoals != null) "${m.homeGoals} – ${m.awayGoals}" else "Live"
        IslandState.show(
            IslandEvent(
                id = nextId++, kind = EventKind.Match,
                label = score, detail = m.clock,
                title = "${m.home} vs ${m.away}", text = "Counter-Strike · maps won",
                glyph = m.home.take(1), accent = 0xFFF5A623, live = true, key = key, extra = m,
            ),
        )
    }

    private companion object {
        const val LiveMs = 60_000L
        const val IdleMs = 15 * 60_000L
        const val StaleMs = 5 * 60_000L
    }
}
