package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.DspJsonCodec
import com.example.dsp.DspConfiguration
import com.example.dsp.FilterSlope
import com.example.dsp.FilterType
import com.example.ui.DspConsoleApp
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
    fun `preset json and compressed share code roundtrip cleanly for 2_1`() {
        val original = DspConfiguration(presetName = "Test 2.1 SQ").let { cfg ->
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
            cfg.copy(channels = listOf(updatedCh0) + cfg.channels.drop(1), linkLR = false)
        }

        val json = DspJsonCodec.toJsonString(original)
        val decodedJson = DspJsonCodec.fromJsonString(json).getOrThrow()
        assertEquals("Test 2.1 SQ", decodedJson.presetName)
        assertEquals(3, decodedJson.channels.size)
        assertEquals(false, decodedJson.linkLR)
        assertEquals(101f, decodedJson.channels[0].crossover.hpFreqHz, 0.01f)
        assertEquals(FilterSlope.DB_42, decodedJson.channels[0].crossover.lpSlope)

        val shareCode = DspJsonCodec.encodeShareCode(original)
        assertTrue(shareCode.startsWith("JILE-DSP-v1:"))
        val decodedCode = DspJsonCodec.decodeShareInput(shareCode).getOrThrow()
        assertEquals("Test 2.1 SQ", decodedCode.presetName)
        assertEquals(-2.5f, decodedCode.channels[0].levelDb, 0.01f)
    }

    @Test
    fun `clean 2_1 console navigates through Settings, 5 Themes, Dual BT, FX and Guide`() {
        composeTestRule.setContent {
            DspConsoleApp()
        }
        composeTestRule.waitForIdle()

        // Main EQ console + 2.1 channel selector bar (NO Play button!)
        composeTestRule.onNodeWithTag("audio_play_toggle").assertDoesNotExist()
        composeTestRule.onNodeWithTag("spectrum_source_toggle").assertIsDisplayed()
        composeTestRule.onNodeWithTag("frequency_response_graph").assertIsDisplayed()
        composeTestRule.onNodeWithTag("channel_chip_L").assertIsDisplayed()
        composeTestRule.onNodeWithTag("channel_chip_R").assertIsDisplayed()
        composeTestRule.onNodeWithTag("channel_chip_SUB").assertIsDisplayed()
        composeTestRule.onNodeWithTag("link_lr_btn").assertIsDisplayed()

        // Open 2.1 Output & FX tab
        composeTestRule.onNodeWithTag("nav_mixer_fx").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("output_21_L").assertIsDisplayed()
        composeTestRule.onNodeWithTag("output_21_SUB").assertIsDisplayed()

        // Open Settings via top Settings button -> Verify Spectrum Source/Gain/Smoothing & Switch Theme
        composeTestRule.onNodeWithTag("top_settings_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_rta_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("rta_source_device_music").assertIsDisplayed()
        composeTestRule.onNodeWithTag("rta_source_microphone").performClick()
        composeTestRule.onNodeWithTag("settings_rta_gain_slider").assertIsDisplayed()
        composeTestRule.onNodeWithTag("rta_smooth_fast").performClick()

        composeTestRule.onNodeWithTag("theme_cyber_cyan").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("theme_pearl_studio").performScrollTo().assertIsDisplayed()

        // Open Guide from Settings
        composeTestRule.onNodeWithTag("open_guide_from_settings").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("guide_topic_bt").assertIsDisplayed()

        // Open Dual Bluetooth via top BT pill
        composeTestRule.onNodeWithTag("top_bt_pill").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bt_standard_audio_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bt_loopback_btn").performScrollTo().assertIsDisplayed()
    }
}
