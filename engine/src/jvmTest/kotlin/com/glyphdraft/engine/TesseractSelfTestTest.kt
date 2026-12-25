package com.glyphdraft.engine

import com.glyphdraft.core.Outcome
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue

class TesseractSelfTestTest {
    @Test
    fun tesseractAndLeptonicaLoadOnTheDesktopRuntime() =
        runTest {
            val outcome = TesseractSelfTest.run()

            val success = assertIs<Outcome.Success<String>>(outcome, outcome.toString())
            assertTrue(success.value.startsWith(TesseractSelfTest.OK_MESSAGE), success.value)
        }
}
