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

/** Payloads drawn into the synthetic ticket corpus; all values are invented. */
object Fixtures {
    const val CINEMA_QR = "CIN-2026-12-24-R4-S12-000042"
    val FOUR_SEATS = listOf("CIN3-S01-7731", "CIN3-S02-7731", "CIN3-S03-7731", "CIN3-S04-7731")
    const val EVENT_CODE39 = "ARENA-GATE-B-990142"
    const val CONCERT_PDF417 = "CONCERT|2026-12-24|BLOCK C|ROW 9|SEAT 3|TX0099812"

    /** UIC 918.3 shape: "#UT" header followed by zlib-compressed binary content. */
    val RAIL_BINARY: String = "#UT01" + String(
        byteArrayOf(0x78, 0x9C.toByte(), 0x01, 0x02, 0x7F, 0x00, 0x1F, 0x8B.toByte(), 0x10, 0xFE.toByte(), 0x03, 0x41),
        Charsets.ISO_8859_1,
    )
}
