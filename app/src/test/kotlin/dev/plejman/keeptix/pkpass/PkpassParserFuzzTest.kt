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
package dev.plejman.keeptix.pkpass

import com.code_intelligence.jazzer.junit.FuzzTest

/**
 * Hostile bytes from a share must end in a draft or [PkpassRejected], never another exception,
 * a hang or an out-of-memory. `./gradlew ci` replays the seeds in PkpassParserFuzzTestInputs;
 * JAZZER_FUZZ=1 explores for the time below (CI runs it time-boxed).
 */
class PkpassParserFuzzTest {

    private val parser = PkpassParser()

    @FuzzTest(maxDuration = "2m")
    fun parse(archive: ByteArray) {
        try {
            parser.parse(archive)
        } catch (expected: PkpassRejected) {
            // Rejected cleanly: the only allowed failure.
        }
    }
}
