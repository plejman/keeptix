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
package dev.plejman.keeptix.ui

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

/** The date picker reports UTC midnight; the user means a local wall-clock time. */
class PickedTimeTest {

    private val helsinki = ZoneId.of("Europe/Helsinki")
    private val christmasEveUtcMidnight = Instant.parse("2026-12-24T00:00:00Z").toEpochMilli()

    @Test fun `evening in Helsinki in winter is two hours ahead of UTC`() =
        assertEquals(Instant.parse("2026-12-24T17:30:00Z"), pickedInstant(christmasEveUtcMidnight, 19, 30, helsinki))

    @Test fun `just after local midnight stays on the picked day`() =
        assertEquals(Instant.parse("2026-12-23T22:05:00Z"), pickedInstant(christmasEveUtcMidnight, 0, 5, helsinki))

    @Test fun `summer time is three hours ahead`() =
        assertEquals(
            Instant.parse("2026-07-01T09:00:00Z"),
            pickedInstant(Instant.parse("2026-07-01T00:00:00Z").toEpochMilli(), 12, 0, helsinki),
        )

    @Test fun `the picker opens on the local day of an existing time`() =
        assertEquals(christmasEveUtcMidnight, pickerDateMillis(Instant.parse("2026-12-23T22:05:00Z"), helsinki))
}
