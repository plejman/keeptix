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

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * Regenerates the synthetic ticket corpus in src/test/resources/tickets. Every name,
 * number and venue is invented, so the corpus carries no personal data.
 *
 * Run: KEEPTIX_REGEN_FIXTURES=1 ./gradlew :app:testDebugUnitTest --tests '*TicketFixtureGenerator*'
 */
class TicketFixtureGenerator {

    @Test fun regenerate() {
        assumeTrue(System.getenv("KEEPTIX_REGEN_FIXTURES") == "1")
        val dir = File("src/test/resources/tickets").apply { mkdirs() }

        screenshot("Cinema 7 - Row 4 Seat 12") { g ->
            g.code(Fixtures.CINEMA_QR, BarcodeFormat.QR_CODE, x = 240, y = 700, w = 600, h = 600)
        }.save(dir, "cinema-single-qr.png")

        screenshot("Cinema 3 - 4 tickets") { g ->
            Fixtures.FOUR_SEATS.forEachIndexed { i, payload ->
                g.code(payload, BarcodeFormat.QR_CODE, x = 90 + (i % 2) * 480, y = 500 + (i / 2) * 560, w = 420, h = 420)
            }
        }.save(dir, "cinema-four-seats.png")

        screenshot("Regional train - 2nd class") { g ->
            g.code(Fixtures.RAIL_BINARY, BarcodeFormat.AZTEC, x = 240, y = 700, w = 600, h = 600, charset = Charsets.ISO_8859_1)
        }.save(dir, "rail-binary-aztec.png")

        screenshot("Arena event - Gate B") { g ->
            g.code(Fixtures.EVENT_CODE39, BarcodeFormat.CODE_39, x = 90, y = 800, w = 900, h = 260)
        }.save(dir, "event-code39.png")

        screenshot("Booking confirmation - no code") { _ -> }.save(dir, "no-code.png")

        screenshot("Concert - page 1 of 2") { g ->
            g.code(Fixtures.CONCERT_PDF417, BarcodeFormat.PDF_417, x = 90, y = 900, w = 900, h = 300)
        }.save(dir, "concert-page-1.png")
        screenshot("Concert - page 2 of 2 (receipt)") { g ->
            g.code(Fixtures.CONCERT_PDF417, BarcodeFormat.PDF_417, x = 140, y = 1500, w = 800, h = 260)
        }.save(dir, "concert-page-2.png")
    }

    private fun screenshot(title: String, draw: (java.awt.Graphics2D) -> Unit): BufferedImage {
        val img = BufferedImage(1080, 2400, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.color = Color(0xF4, 0xF1, 0xEA); g.fillRect(0, 0, img.width, img.height)
        g.color = Color(0x2E, 0x3B, 0x4E); g.fillRect(0, 0, img.width, 220)
        g.color = Color.WHITE; g.font = Font(Font.SANS_SERIF, Font.BOLD, 56); g.drawString(title, 60, 140)
        g.color = Color(0x33, 0x33, 0x33); g.font = Font(Font.SANS_SERIF, Font.PLAIN, 40)
        g.drawString("Sample Venue, Example Street 1", 60, 360)
        g.drawString("Sat 24.12.2026 19:30", 60, 420)
        g.color = Color.WHITE; g.fillRect(40, 460, img.width - 80, 1500)
        draw(g)
        g.dispose()
        return img
    }

    private fun java.awt.Graphics2D.code(
        payload: String, format: BarcodeFormat, x: Int, y: Int, w: Int, h: Int,
        charset: java.nio.charset.Charset = Charsets.UTF_8,
    ) {
        val m = MultiFormatWriter().encode(payload, format, w, h, mapOf(EncodeHintType.CHARACTER_SET to charset.name(), EncodeHintType.MARGIN to 2))
        color = Color.WHITE; fillRect(x, y, m.width, m.height)
        color = Color.BLACK
        for (yy in 0 until m.height) for (xx in 0 until m.width) if (m.get(xx, yy)) fillRect(x + xx, y + yy, 1, 1)
    }

    private fun BufferedImage.save(dir: File, name: String) = ImageIO.write(this, "png", File(dir, name))
}
