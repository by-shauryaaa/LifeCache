package com.lifecache.app.engine

import com.lifecache.app.data.db.AppCategory
import com.lifecache.app.data.db.Dataset
import com.lifecache.app.data.db.KnownPlaceEntity
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Developer harness, not a check: runs the engine on a TSV export of a real database and prints
 * every day. Skipped unless LIFECACHE_REAL_DIR (default: <tmp>/lc) holds the export, which lives outside the repo
 * (personal data never goes into git).
 */
class RealDataHarness {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val hhmm = DateTimeFormatter.ofPattern("HH:mm")
    private fun t(m: Long) = hhmm.format(Instant.ofEpochMilli(m).atZone(zone))

    @Test
    fun printRealDays() {
        val dir = (System.getenv("LIFECACHE_REAL_DIR") ?: File(System.getProperty("java.io.tmpdir"), "lc").path).let(::File)
        assumeTrue(File(dir, "real_obs.tsv").exists())
        fun col(s: String) = s.takeIf { it != "~" }
        val obs = File(dir, "real_obs.tsv").readLines().filter { it.isNotBlank() }.map { line ->
            val c = line.split('\t')
            ObservationEntity(
                id = c[0], dataset = Dataset.REAL, source = Source.valueOf(c[1]), startTime = c[2].toLong(),
                endTime = col(c[3])?.toLong(), dayKey = c[4], timeUncertaintySec = c[5].toInt(),
                lat = col(c[6])?.toDouble(), lng = col(c[7])?.toDouble(), accuracyM = col(c[8])?.toFloat(),
                placeId = col(c[9]), title = c[10], text = col(c[11]),
                appCategory = col(c[12])?.let { AppCategory.valueOf(it) }, sourceUri = c[13], reliability = c[14].toDouble(),
            )
        }
        val places = File(dir, "real_places.tsv").readLines().filter { it.isNotBlank() }.map { line ->
            val c = line.split('\t')
            KnownPlaceEntity(c[0], Dataset.REAL, c[1], c[2].toDouble(), c[3].toDouble(), c[4].toDouble())
        }
        val only = System.getenv("LIFECACHE_DAY")
        val out = StringBuilder()
        var total = 0L
        for (day in obs.map { it.dayKey }.distinct().sorted().filter { only == null || it == only }) {
            val started = System.nanoTime()
            val g = Reconstructor.buildDay(Dataset.REAL, day, obs, places, emptyList(), zone)
            total += System.nanoTime() - started
            out.appendLine("=== $day: ${g.events.size} events, ${g.inferences.size} inferences, ${g.contradictions.size} conflicts")
            val members = g.edges.filter { it.type == com.lifecache.app.data.db.EdgeType.SUPPORTS }.groupBy { it.toId }
            val byId = obs.associateBy { it.id }
            for (e in g.events) {
                val m = members[e.id].orEmpty().mapNotNull { byId[it.fromId] }
                val summary = m.groupBy { it.source }.entries.joinToString(" ") { (s, v) -> "${s.name.take(4)}×${v.size}" }
                out.appendLine("  ${t(e.start)}–${t(e.end)}  ${e.title}  [${"%.2f".format(e.confidence)}]  $summary")
                g.inferences.filter { inf -> g.edges.any { it.fromId == inf.id && it.toId == e.id && it.type == com.lifecache.app.data.db.EdgeType.DURING } }
                    .forEach { out.appendLine("      ~ ${t(it.start)} ${it.explanation.substringBefore(". ")} (${"%.2f".format(it.confidence)})") }
            }
            g.inferences.filter { inf -> g.edges.none { it.fromId == inf.id && it.type == com.lifecache.app.data.db.EdgeType.DURING } }
                .forEach { out.appendLine("  ~ ${t(it.start)} ${it.explanation.substringBefore(". ")} (${"%.2f".format(it.confidence)})") }
            g.contradictions.forEach { out.appendLine("  ! ${it.explanation}") }
        }
        out.appendLine("engine time: ${total / 1_000_000} ms")

        // The Ask answers on real data, as the app would show them.
        val labels = places.associate { it.id to it.label }
        val days = obs.map { it.dayKey }.distinct().sorted().map { key ->
            val g = Reconstructor.buildDay(Dataset.REAL, key, obs, places, emptyList(), zone)
            com.lifecache.app.query.DayData(key, g.events, g.inferences, g.contradictions, g.edges, obs.filter { it.dayKey == key }, labels)
        }
        val today = java.time.LocalDate.of(2026, 12, 5)
        for (q in listOf(
            "What happened during my college presentation last Thursday?", "What did I do on Thursday?",
            "When did I do laundry?", "When did I wake up on Wednesday?",
        )) {
            val a = com.lifecache.app.query.QueryEngine.answer(q, today, days, zone)
            val n = a.narrative
            out.appendLine().appendLine("### $q").appendLine("${n?.headline}").appendLine("${n?.summary}")
            n?.notes?.forEach { out.appendLine("  ! ${it.text}") }
            n?.lines?.forEach { out.appendLine("  ${t(it.time)} [${it.kind}] ${it.text}${it.confidence?.let { c -> " (" + "%.2f".format(c) + ")" } ?: ""}") }
        }
        File(dir, "harness_out.txt").writeText(out.toString())
    }
}
