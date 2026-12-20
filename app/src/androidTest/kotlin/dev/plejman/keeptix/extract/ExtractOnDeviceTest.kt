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

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Android compiles regexes with ICU, not the JVM engine the unit tests run on.
 * A pattern the JVM accepts can still throw here, so the extraction runs once on the device.
 */
@RunWith(AndroidJUnit4::class)
class ExtractOnDeviceTest {

    private val today = LocalDate.of(2026, 12, 20)

    @Test fun parsesDatesWithTheDeviceRegexEngine() {
        val parsed = DateTextParser(today).parse("Su 24. joulukuuta klo 19.30 – 21.45, hinta 12,50 €")
        assertEquals(LocalDateTime.of(2026, 12, 24, 19, 30), parsed?.start)
        assertEquals(LocalDateTime.of(2026, 12, 24, 21, 45), parsed?.end)
    }

    @Test fun extractsFieldsWithTheDeviceRegexEngine() {
        val fields = FieldExtractor(DateTextParser(today)).extract(
            listOf(
                TextLine("Elokuva: Dune Part Three"),
                TextLine("Teatteri: Finnkino Plevna"),
                TextLine("Varausnumero: AB12-3456"),
                TextLine("24.12.2026 klo 19.30"),
                TextLine("Sala 3, rząd 5, miejsce 7, 32 zł"),
            ),
        )
        assertEquals("Dune Part Three", fields.title?.value)
        assertEquals("Finnkino Plevna", fields.venue?.value)
        assertEquals("AB12-3456", fields.bookingNumber?.value)
        assertEquals(LocalDateTime.of(2026, 12, 24, 19, 30), fields.time?.start)
    }
}
