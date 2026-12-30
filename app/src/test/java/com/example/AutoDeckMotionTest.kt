package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.ui.motion.AutoDeckMotionCodec
import com.example.ui.motion.AutoDeckMotionConfig
import com.example.ui.motion.AutoDeckMotionMath
import com.example.ui.motion.AutoDeckMotionRepository
import com.example.ui.motion.LocalAutoDeckMotion
import com.example.ui.motion.MotionProfile
import com.example.ui.motion.MotionSettingsSection
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class AutoDeckMotionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun motionConfigAndMath_respectReducedMotionAndClampValues() {
        val immersive = AutoDeckMotionConfig(
            profile = MotionProfile.IMMERSIVE_3D,
            cardDepthEnabled = true,
            screenTransitions3dEnabled = true,
            parallaxEnabled = true
        )
        assertTrue(immersive.effectiveCardDepth)
        assertTrue(immersive.effectiveScreen3d)
        assertTrue(immersive.effectiveParallax)
        assertEquals(260, immersive.transitionDurationMs)
        assertEquals(AutoDeckMotionMath.MAX_TILT_DEGREES, AutoDeckMotionMath.computeDepthTiltDegrees(5f, immersive), 0.001f)
        assertTrue(AutoDeckMotionMath.computeParallaxShiftPx(1f, 2f, 1f, immersive) > 0f)
        assertTrue(AutoDeckMotionMath.resolveCardSpecularAlpha(isLightTheme = true, config = immersive) >
            AutoDeckMotionMath.resolveCardSpecularAlpha(isLightTheme = false, config = immersive))

        val balanced = immersive.copy(profile = MotionProfile.BALANCED)
        assertTrue(balanced.effectiveCardDepth)
        assertTrue(balanced.effectiveScreen3d)
        assertFalse(balanced.effectiveParallax)
        assertEquals(0f, AutoDeckMotionMath.computeParallaxShiftPx(1f, 2f, 1f, balanced), 0.001f)
        assertEquals(190, balanced.transitionDurationMs)

        val reduced = immersive.copy(profile = MotionProfile.REDUCED)
        assertTrue(reduced.isReducedMotion)
        assertFalse(reduced.effectiveCardDepth)
        assertFalse(reduced.effectiveScreen3d)
        assertFalse(reduced.effectiveParallax)
        assertEquals(90, reduced.transitionDurationMs)
        assertEquals(0f, AutoDeckMotionMath.computeDepthTiltDegrees(1f, reduced), 0.001f)
        assertEquals(0f, AutoDeckMotionMath.resolveCardSpecularAlpha(isLightTheme = false, config = reduced), 0.001f)
        assertEquals(1f, AutoDeckMotionMath.resolvePressScale(isPressed = true, config = reduced), 0.001f)
    }

    @Test
    fun motionCodecAndRepository_persistAcrossInstancesAndRecoverFromCorruptJson() {
        val fallback = AutoDeckMotionCodec.decode("{invalid-json")
        assertEquals(MotionProfile.IMMERSIVE_3D, fallback.profile)
        assertFalse(fallback.parallaxEnabled)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo1 = AutoDeckMotionRepository(context)
        val saved = AutoDeckMotionConfig(
            profile = MotionProfile.REDUCED,
            cardDepthEnabled = false,
            screenTransitions3dEnabled = true,
            parallaxEnabled = true
        )
        repo1.update(saved)

        val repo2 = AutoDeckMotionRepository(context)
        assertEquals(MotionProfile.REDUCED, repo2.config.value.profile)
        assertFalse(repo2.config.value.cardDepthEnabled)
        assertTrue(repo2.config.value.screenTransitions3dEnabled)
        assertTrue(repo2.config.value.parallaxEnabled)
        assertFalse(repo2.config.value.effectiveParallax) // Disabled automatically in REDUCED!
    }

    @Test
    fun motionSettingsSection_switchesProfilesDisablesTogglesAndPreviewsPanel() {
        val configState = mutableStateOf(AutoDeckMotionConfig())

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                CompositionLocalProvider(LocalAutoDeckMotion provides configState.value) {
                    Box(modifier = Modifier.size(900.dp, 680.dp).padding(16.dp)) {
                        MotionSettingsSection(
                            config = configState.value,
                            onConfigChange = { configState.value = it }
                        )
                    }
                }
            }
        }

        // Default 3D Cockpit: parallax toggle enabled
        composeTestRule.onNodeWithTag("motion_card_depth_switch").assertIsEnabled()
        composeTestRule.onNodeWithTag("motion_screen_transitions_switch").assertIsEnabled()
        composeTestRule.onNodeWithTag("motion_parallax_switch").assertIsEnabled()

        // Toggle Preview Panel open
        composeTestRule.onNodeWithTag("motion_preview_panel_button").performClick()
        composeTestRule.onNodeWithTag("motion_preview_panel_content").assertIsDisplayed()

        // Switch to Balanced: parallax toggle disabled, depth/transitions still enabled
        composeTestRule.onNodeWithTag("motion_profile_balanced").performClick()
        assertEquals(MotionProfile.BALANCED, configState.value.profile)
        composeTestRule.onNodeWithTag("motion_card_depth_switch").assertIsEnabled()
        composeTestRule.onNodeWithTag("motion_parallax_switch").assertIsNotEnabled()

        // Switch to Reduced Animation: all 3 switches disabled
        composeTestRule.onNodeWithTag("motion_profile_reduced").performClick()
        assertEquals(MotionProfile.REDUCED, configState.value.profile)
        composeTestRule.onNodeWithTag("motion_card_depth_switch").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("motion_screen_transitions_switch").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("motion_parallax_switch").assertIsNotEnabled()
    }
}
