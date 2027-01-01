package com.example.hp.findyou

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Exercise the real Activity, DataStore and ViewModel, intercepting the handoff before any send. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34, 37])
class MainActivityTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun savingAndPreviewingDoNotInitiateCommunication() {
        val activity = shadowOf(compose.activity)
        waitFor("添加家人电话")
        tap("添加家人电话")
        compose.onNode(hasSetTextAction()).performTextInput("+1 415 555 0101")
        tap("保存号码")
        waitFor("+14155550101")
        tap("发短信求助")
        compose.onNodeWithText("我需要帮助，请尽快回电。").assertIsDisplayed()
        assertNull(activity.nextStartedActivity)
        tap("取消")
        assertNull(activity.nextStartedActivity)

        tap("报平安")
        tap("打开短信")
        val handoff = requireNotNull(activity.nextStartedActivity)
        assertEquals(Intent.ACTION_SENDTO, handoff.action)
        assertEquals("smsto", handoff.scheme)
        assertEquals("+14155550101", handoff.data?.schemeSpecificPart)
        assertEquals("我现在安全，请放心。", handoff.getStringExtra("sms_body"))
        compose.waitForIdle()
        compose.onNodeWithText("短信预览").assertDoesNotExist()
        assertNull(activity.nextStartedActivity)
    }

    private fun tap(text: String) {
        compose.onNodeWithText(text).performScrollTo().performClick()
    }

    private fun waitFor(text: String) {
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
