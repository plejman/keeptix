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

/** A recognised line of text; [height] in px from OCR, 0 when unknown (shared plain text). */
data class TextLine(val text: String, val height: Int = 0)

/** A prefilled review field; [certain] false = highlighted for checking (story 6). */
data class Field<T>(val value: T, val certain: Boolean)

data class ExtractedFields(
    val title: Field<String>?,
    val venue: Field<String>?,
    val bookingNumber: Field<String>?,
    val time: ParsedWhen?,
)

/**
 * Rules that turn ticket or e-mail text into review fields. Labelled values ("Venue: …",
 * "Varausnumero: …") are certain; guesses (largest text, venue words) are not.
 */
class FieldExtractor(private val dates: DateTextParser) {

    fun extract(lines: List<TextLine>): ExtractedFields {
        val clean = lines.map { it.copy(text = it.text.trim()) }.filter { it.text.isNotEmpty() }
        val booking = bookingNumber(clean)
        val venue = labelled(clean, VENUE_LABEL)?.let { Field(it, true) }
            ?: clean.firstOrNull { VENUE_WORD.containsMatchIn(it.text) && !isDataLine(it.text) }?.let { Field(it.text, false) }
        val title = labelled(clean, TITLE_LABEL)?.let { Field(it, true) } ?: guessTitle(clean, venue?.value)
        return ExtractedFields(title, venue, booking, dates.parse(clean.joinToString("\n") { it.text }))
    }

    private fun labelled(lines: List<TextLine>, label: Regex): String? =
        lines.firstNotNullOfOrNull { label.find(it.text)?.groupValues?.get(1)?.trim() }
            ?.takeIf { value -> value.any(Char::isLetter) }

    private fun bookingNumber(lines: List<TextLine>): Field<String>? {
        lines.forEachIndexed { i, line ->
            val label = BOOKING_LABEL.find(line.text) ?: return@forEachIndexed
            val sameLine = BOOKING_VALUE.find(line.text.substring(label.range.last + 1))?.value
            val nextLine = lines.getOrNull(i + 1)?.text?.takeIf { BOOKING_VALUE.matches(it) }
            (sameLine ?: nextLine)?.let { return Field(it, true) }
        }
        return null
    }

    private fun guessTitle(lines: List<TextLine>, venue: String?): Field<String>? {
        val eligible = lines.filter { l ->
            l.text != venue && l.text.count(Char::isLetter) >= 3 && !isDataLine(l.text) &&
                !GENERIC.matches(l.text) && !GREETING.containsMatchIn(l.text)
        }
        val pick = if (lines.any { it.height > 0 }) eligible.maxByOrNull { it.height } else eligible.firstOrNull()
        return pick?.let { Field(it.text, false) }
    }

    /** Lines that carry dates, seats, prices or labels rather than a name. */
    private fun isDataLine(text: String) =
        dates.parse(text) != null || BOOKING_LABEL.containsMatchIn(text) || SEAT_OR_PRICE.containsMatchIn(text) ||
            TITLE_LABEL.containsMatchIn(text) || VENUE_LABEL.containsMatchIn(text)

    private companion object {
        val I = setOf(RegexOption.IGNORE_CASE)
        val TITLE_LABEL = Regex(
            """^(?:event|movie|film|show|concert|tapahtuma|elokuva|esitys|konsertti|wydarzenie|spektakl|seans|koncert)\s*:\s*(.+)$""", I,
        )
        val VENUE_LABEL = Regex(
            """^(?:venue|location|place|address|tapahtumapaikka|paikka|osoite|teatteri|miejsce|adres|lokalizacja)\s*:\s*(.+)$""", I,
        )
        val VENUE_WORD = Regex(
            """\b(?:kino|cinema|teatteri|theatre|theater|teatr|arena|areena|stadion|stadium|ravintola|restaurant|restauracja|hotel|hotelli|musiikkitalo|filharmonia|klubi|club)\b""",
            I,
        )
        val BOOKING_LABEL = Regex(
            """\b(?:varausnumero|varaustunnus|varauskoodi|tilausnumero|booking (?:number|reference|ref|code)|reservation (?:number|code)|confirmation (?:number|code)|order (?:number|no\.?)|numer rezerwacji|kod rezerwacji|nr rezerwacji|numer zamówienia|pnr)\b""",
            I,
        )
        /** At least four characters, at least one digit: "KA-889123", "4471-2290". */
        val BOOKING_VALUE = Regex("""(?=[A-Z0-9-]*\d)[A-Z0-9][A-Z0-9-]{3,}""")
        val SEAT_OR_PRICE = Regex("""\b(?:sali|rivi|paikka|row|seat|rząd|miejsce|sala|hinta|price|cena)\b|€|(?<!\p{L})zł(?!\p{L})""", I)
        val GENERIC = Regex("""(?:e-?|mobile )?(?:ticket|lippu|bilet|e-lippu)s?""", I)
        val GREETING = Regex("""^(?:hei|moi|hyvä|hello|hi|dear|dzień dobry|szanown|witaj|do zobaczenia|kiitos|thank)""", I)
    }
}
