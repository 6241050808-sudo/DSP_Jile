package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.DspJsonCodec
import com.example.dsp.DspConfiguration
import com.example.dsp.FilterSlope
import com.example.dsp.FilterType
import com.example.ui.DspConsoleApp
import com.example.ui.theme.JileDspTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app name matches Jile DSP Tune`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Jile DSP Tune", appName)
    }

    @Test
    fun `preset json and compressed share code roundtrip cleanly`() {
        val original = DspConfiguration(presetName = "Test Car SQ").let { cfg ->
            val updatedCh0 = cfg.channels[0].copy(
                levelDb = -2.5f,
                crossover = cfg.channels[0].crossover.copy(
                    hpFreqHz = 101f,
                    hpType = FilterType.BUTTERWORTH,
                    hpSlope = FilterSlope.DB_18,
                    lpFreqHz = 3500f,
                    lpSlope = FilterSlope.DB_42
                )
            )
            cfg.copy(channels = listOf(updatedCh0) + cfg.channels.drop(1))
        }

        val json = DspJsonCodec.toJsonString(original)
        val decodedJson = DspJsonCodec.fromJsonString(json).getOrThrow()
        assertEquals("Test Car SQ", decodedJson.presetName)
        assertEquals(101f, decodedJson.channels[0].crossover.hpFreqHz, 0.01f)
        assertEquals(FilterSlope.DB_42, decodedJson.channels[0].crossover.lpSlope)

        val shareCode = DspJsonCodec.encodeShareCode(original)
        assertTrue(shareCode.startsWith("JILE-DSP-v1:"))
        val decodedCode = DspJsonCodec.decodeShareInput(shareCode).getOrThrow()
        assertEquals("Test Car SQ", decodedCode.presetName)
        assertEquals(-2.5f, decodedCode.channels[0].levelDb, 0.01f)
    }

    @Test
    fun `console UI renders and navigates across DSP tabs and guide`() {
        composeTestRule.setContent {
            JileDspTheme {
                DspConsoleApp()
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("frequency_response_graph").assertIsDisplayed()
        composeTestRule.onNodeWithTag("top_bt_pill").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bt_loopback_btn").assertIsDisplayed()

        composeTestRule.onNodeWithTag("top_guide_pill").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("guide_topic_bt").assertIsDisplayed()
    }
}
