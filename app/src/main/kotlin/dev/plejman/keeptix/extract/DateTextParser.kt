/*
 * Copyright 2026 The Keeptix authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.plejman.keeptix.extract

import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** When an event happens, as read from ticket text. [certain] false = highlight for review (story 6). */
data class ParsedWhen(val start: LocalDateTime, val end: LocalDateTime?, val certain: Boolean)

/**
 * Finds the event date and time in OCR or email text: numeric formats, and month names in
 * English, Finnish and Polish. Ambiguous `a/b/yyyy` dates are read day-first and flagged.
 * A date without a year is the next such day on or after [today].
 */
class DateTextParser(private val today: LocalDate) {

    fun parse(text: String): ParsedWhen? {
        val lines = text.lines()
        val candidates = lines.flatMapIndexed { i, line ->
            if (PURCHASE.containsMatchIn(line)) return@flatMapIndexed emptyList()
            val dates = findDates(line)
            dates.map { d ->
                val rest = line.removeRanges(dates.map { it.range })
                val next = lines.getOrNull(i + 1)?.takeIf { findDates(it).isEmpty() && !PURCHASE.containsMatchIn(it) }
                val times = findTimes(rest).ifEmpty { next?.let(::findTimes).orEmpty() }
                Candidate(d.date, times.getOrNull(0), times.getOrNull(1), d.ambiguous)
            }
        }
        if (candidates.isEmpty()) return null
        val chosen = candidates.firstOrNull { it.time != null } ?: candidates.first()
        val start = chosen.date.atTime(chosen.time ?: LocalTime.MIDNIGHT)
        val end = chosen.endTime?.let { t -> chosen.date.atTime(t).let { if (it.isBefore(start)) it.plusDays(1) else it } }
        val distinct = candidates.map { it.date to it.time }.distinct().size
        return ParsedWhen(start, end, certain = !chosen.ambiguous && chosen.time != null && distinct == 1)
    }

    private class Candidate(val date: LocalDate, val time: LocalTime?, val endTime: LocalTime?, val ambiguous: Boolean)

    private class FoundDate(val date: LocalDate, val ambiguous: Boolean, val range: IntRange)

    private fun findDates(line: String): List<FoundDate> {
        val found = mutableListOf<FoundDate>()
        fun add(m: MatchResult, day: Int, month: Int, year: Int?, ambiguous: Boolean = false) {
            val date = resolve(day, month, year) ?: return
            found += FoundDate(date, ambiguous, m.range)
        }
        ISO.findAll(line).forEach { m -> val (y, mo, d) = m.destructured; add(m, d.toInt(), mo.toInt(), y.toInt()) }
        DOTTED.findAll(line).forEach { m -> val (d, mo, y) = m.destructured; add(m, d.toInt(), mo.toInt(), year(y)) }
        SLASHED.findAll(line).forEach { m ->
            val (a, b, y) = m.destructured.toList().map { it.toInt() }
            when {
                a > 12 -> add(m, a, b, year(y.toString()))
                b > 12 -> add(m, b, a, year(y.toString())) // month-first (US)
                else -> add(m, a, b, year(y.toString()), ambiguous = a != b)
            }
        }
        DAY_MONTH_NAME.findAll(line).forEach { m ->
            val (d, word, y) = m.destructured
            monthOf(word)?.let { add(m, d.toInt(), it, year(y)) }
        }
        MONTH_NAME_DAY.findAll(line).forEach { m ->
            val (word, d, y) = m.destructured
            monthOf(word)?.let { add(m, d.toInt(), it, year(y)) }
        }
        // Several patterns can match overlapping text: keep the earliest, longest match.
        return found.sortedWith(compareBy({ it.range.first }, { -it.range.last }))
            .fold(mutableListOf()) { kept, f -> if (kept.none { it.range.last >= f.range.first }) kept += f; kept }
    }

    private fun findTimes(text: String): List<LocalTime> {
        val matches = TIME.findAll(text).toList()
        val first = matches.firstOrNull() ?: return listOfNotNull(
            HOUR_ONLY.find(text)?.groupValues?.get(1)?.toInt()?.takeIf { it < 24 }?.let { LocalTime.of(it, 0) },
        )
        val start = toTime(first) ?: return emptyList()
        val second = matches.getOrNull(1)
        val isRange = second != null && RANGE_GAP.matches(text.substring(first.range.last + 1, second.range.first))
        return listOfNotNull(start, if (isRange) toTime(second!!) else null)
    }

    private fun toTime(m: MatchResult): LocalTime? {
        var hour = m.groupValues[1].toInt()
        val minute = m.groupValues[2].toInt()
        when (m.groupValues[3].lowercase()) {
            "a" -> if (hour == 12) hour = 0
            "p" -> if (hour < 12) hour += 12
        }
        return if (hour in 0..23 && minute in 0..59) LocalTime.of(hour, minute) else null
    }

    private fun year(text: String): Int? = when (text.length) {
        4 -> text.toInt()
        2 -> 2000 + text.toInt()
        else -> null
    }

    private fun resolve(day: Int, month: Int, year: Int?): LocalDate? = try {
        if (year != null) {
            LocalDate.of(year, month, day)
        } else {
            LocalDate.of(today.year, month, day).let { if (it.isBefore(today)) it.plusYears(1) else it }
        }
    } catch (_: DateTimeException) {
        null
    }

    private fun String.removeRanges(ranges: List<IntRange>): String {
        val chars = toCharArray()
        ranges.forEach { r -> for (i in r) chars[i] = ' ' }
        return String(chars)
    }

    private companion object {
        val I = setOf(RegexOption.IGNORE_CASE)
        val ISO = Regex("""(?<!\d)(\d{4})-(\d{1,2})-(\d{1,2})(?!\d)""")
        val DOTTED = Regex("""(?<![\d.])(\d{1,2})\.(\d{1,2})\.(\d{4}|\d{2})?(?![\d.])""")
        val SLASHED = Regex("""(?<![\d/])(\d{1,2})/(\d{1,2})/(\d{4})(?![\d/])""")
        val DAY_MONTH_NAME = Regex("""(?<![\d.])(\d{1,2})\.?\s+(\p{L}{3,})\.?(?:,?\s+(\d{4}))?(?!\d)""")
        val MONTH_NAME_DAY = Regex("""(?<!\p{L})(\p{L}{3,})\.?\s+(\d{1,2})(?:st|nd|rd|th)?(?!\d)(?:,?\s+(\d{4}))?(?!\d)""", I)
        val TIME = Regex(
            """(?<![\d.:])(\d{1,2})[:.](\d{2})(?![\d.:])(?:\s*([ap])\.?\s?m\b\.?)?(?!\s*(?:€|eur|zł|pln|kr|\$))""", I,
        )
        val HOUR_ONLY = Regex("""\b(?:klo|kl\.|godz\.?|at|o)\s+(\d{1,2})(?![\d:.])""", I)
        val RANGE_GAP = Regex("""\s*[-–—]\s*""")
        val PURCHASE = Regex(
            """ostettu|tilattu|ostopäivä|purchased|order date|ordered|booked on|issued|printed|tulostettu|data zakupu|zakupiono|kupiono|data zamówienia""",
            I,
        )

        val FI_STEMS = listOf("tammi", "helmi", "maalis", "huhti", "touko", "kesä", "heinä", "elo", "syys", "loka", "marras", "joulu")
        val EN = listOf("january", "february", "march", "april", "may", "june", "july", "august", "september", "october", "november", "december")
        val PL = listOf("sty", "lut", "mar", "kwi", "maj", "cze", "lip", "sie", "wrz", "paź", "lis", "gru")

        fun monthOf(word: String): Int? {
            val w = word.lowercase()
            FI_STEMS.indexOfFirst { w.startsWith(it + "k") }.takeIf { it >= 0 }?.let { return it + 1 }
            if (w == "sept") return 9
            EN.indexOfFirst { it.startsWith(w) }.takeIf { it >= 0 }?.let { return it + 1 }
            PL.indexOfFirst { w.startsWith(it) }.takeIf { it >= 0 }?.let { return it + 1 }
            if (w == "paz" || w.startsWith("pazdz")) return 10
            if (w.startsWith("wrze")) return 9
            return null
        }
    }
}
