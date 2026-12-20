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

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** PRD story 5: review fields prefilled from ticket text, each with a confidence flag. */
class FieldExtractorTest {

    private val extractor = FieldExtractor(DateTextParser(today = LocalDate.of(2026, 12, 20)))

    /** OCR of a Finnish cinema ticket screenshot; heights are text-line heights in px. */
    private val finnishCinema = listOf(
        TextLine("Kino Aurora", 40),
        TextLine("AVATAR: TULI JA TUHKA", 72),
        TextLine("ti 24.12. klo 19.30", 36),
        TextLine("Sali 7, Rivi 4, Paikka 12", 32),
        TextLine("Varausnumero: KA-889123", 30),
        TextLine("Hinta 14,90 €", 30),
    )

    /** Plain text of a Polish restaurant confirmation e-mail (no line heights). */
    private val polishRestaurant = """
        Dzień dobry,
        Potwierdzamy rezerwację stolika w restauracji Pod Lipą.
        Data: 3 stycznia 2027, godz. 19:00
        Numer rezerwacji: PL-55731
        Adres: ul. Przykładowa 1, Kraków
        Do zobaczenia!
    """.trimIndent().lines().map { TextLine(it) }

    /** OCR of an English e-ticket with labelled fields. */
    private val englishEvent = listOf(
        TextLine("E-TICKET", 50),
        TextLine("Event: Example Band Live", 34),
        TextLine("Venue: Sample Arena, Tampere", 30),
        TextLine("Sat, Jan 9 at 8:00 PM", 30),
        TextLine("Order number", 26),
        TextLine("4471-2290", 30),
    )

    /** OCR of a Finnkino-style ticket screenshot: the headline is the cinema, the film is not shown. */
    private val cinemaWithoutFilm = listOf(
        TextLine("ALKAA: 5 PV 5 T 54 MIN 42 SEK", 28),
        TextLine("Aurinko Tampere", 52),
        TextLine("ZX9QK47", 34),
        TextLine("SALI: Sali 3", 26),
        TextLine("PAIKAT: Rivi 8, Paikat 4-5", 26),
        TextLine("NÄYTÖSAIKA: 27.12.2026, klo 18:00", 26),
    )

    @Test fun `labelled seats are certain`() =
        assertEquals(Field("Rivi 8, Paikat 4-5", certain = true), extractor.extract(cinemaWithoutFilm).seats)

    @Test fun `a row in a data line gives likely seats`() =
        assertEquals(Field("Rivi 4, Paikka 12", certain = false), extractor.extract(finnishCinema).seats)

    @Test fun `on a ticket with a hall but no venue the headline is the venue, not the title`() {
        val fields = extractor.extract(cinemaWithoutFilm)
        assertEquals(Field("Aurinko Tampere", certain = false), fields.venue)
        assertNull(fields.title)
    }

    @Test fun `a bare code under the QR is never the title`() =
        assertNull(extractor.extract(listOf(TextLine("Kino Aurinko", 30), TextLine("ZX9QK47", 34))).title)

    @Test fun `tilaustunnus labels a booking number`() =
        assertEquals(
            Field("ZX9QK47", certain = true),
            extractor.extract(listOf(TextLine("Yhteensä: 45,80 €"), TextLine("Tilaustunnus: ZX9QK47"))).bookingNumber,
        )

    @Test fun `largest text on a ticket is a likely title`() =
        assertEquals(Field("AVATAR: TULI JA TUHKA", certain = false), extractor.extract(finnishCinema).title)

    @Test fun `a venue word gives a likely venue`() =
        assertEquals(Field("Kino Aurora", certain = false), extractor.extract(finnishCinema).venue)

    @Test fun `a labelled booking number is certain`() {
        assertEquals(Field("KA-889123", certain = true), extractor.extract(finnishCinema).bookingNumber)
        assertEquals(Field("PL-55731", certain = true), extractor.extract(polishRestaurant).bookingNumber)
    }

    @Test fun `a booking number on the line after its label is found`() =
        assertEquals(Field("4471-2290", certain = true), extractor.extract(englishEvent).bookingNumber)

    @Test fun `labelled title and venue are certain`() {
        val fields = extractor.extract(englishEvent)
        assertEquals(Field("Example Band Live", certain = true), fields.title)
        assertEquals(Field("Sample Arena, Tampere", certain = true), fields.venue)
    }

    @Test fun `an address label gives the venue of an e-mail confirmation`() =
        assertEquals(Field("ul. Przykładowa 1, Kraków", certain = true), extractor.extract(polishRestaurant).venue)

    @Test fun `without heights the first meaningful line after a greeting is the title guess`() =
        assertEquals(
            Field("Potwierdzamy rezerwację stolika w restauracji Pod Lipą.", certain = false),
            extractor.extract(polishRestaurant).title,
        )

    @Test fun `the event time comes from the date parser`() {
        assertEquals(ParsedWhen(LocalDateTime.of(2026, 12, 24, 19, 30), null, true), extractor.extract(finnishCinema).time)
        assertEquals(ParsedWhen(LocalDateTime.of(2027, 1, 9, 20, 0), null, true), extractor.extract(englishEvent).time)
        assertEquals(ParsedWhen(LocalDateTime.of(2027, 1, 3, 19, 0), null, true), extractor.extract(polishRestaurant).time)
    }

    @Test fun `no text gives no fields`() {
        val fields = extractor.extract(emptyList())
        assertNull(fields.title)
        assertNull(fields.venue)
        assertNull(fields.bookingNumber)
        assertNull(fields.time)
    }
}
