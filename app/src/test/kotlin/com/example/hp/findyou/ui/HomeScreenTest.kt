package com.example.hp.findyou.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.hp.findyou.Draft
import com.example.hp.findyou.HomeAction
import com.example.hp.findyou.HomeState
import com.example.hp.findyou.LocationStatus
import com.example.hp.findyou.MessageKind
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HomeScreenTest {
    @get:Rule val compose = createComposeRule()
    private val state = mutableStateOf(HomeState(loading = false, phone = "13800138000"))
    private val actions = mutableListOf<HomeAction>()

    private fun show(fontScale: Float = 1f) {
        compose.setContent {
            val density = Density(LocalDensity.current.density, fontScale)
            CompositionLocalProvider(LocalDensity provides density) {
                FindYouTheme {
                    Box(Modifier.size(320.dp, 480.dp)) {
                        HomeScreen(state.value) { actions.add(it) }
                    }
                }
            }
        }
    }

    @Test
    fun compactScreenWithLargeTextKeepsActionsReachable() {
        show(fontScale = 2f)
        compose.onNodeWithContentDescription("隐私说明").assertHasClickAction()
        listOf("给家人打电话", "发短信求助", "报平安", "让手机响铃").forEach {
            compose.onNodeWithText(it).performScrollTo().assertIsDisplayed().assertHasClickAction().performClick()
        }
        compose.runOnIdle {
            assertEquals(
                listOf(
                    HomeAction.Dial,
                    HomeAction.Write(MessageKind.HELP),
                    HomeAction.Write(MessageKind.SAFE),
                    HomeAction.StartSignal,
                ),
                actions,
            )
        }
    }

    @Test
    fun deletionRequiresSecondExplicitChoice() {
        state.value = state.value.copy(editorOpen = true)
        show()
        compose.onNodeWithText("删除号码").performClick()
        compose.onNodeWithText("删除家人电话？").assertIsDisplayed()
        compose.onNodeWithText("取消").performClick()
        compose.runOnIdle { assertEquals(emptyList<HomeAction>(), actions) }
        compose.onNodeWithText("删除号码").performClick()
        compose.onNodeWithText("删除号码").performClick()
        compose.runOnIdle { assertEquals(listOf(HomeAction.DeleteContact), actions) }
    }

    @Test
    fun locationIsOptionalAndOpeningSmsWaitsForSearchToFinishOrBeCancelled() {
        val draft = Draft(MessageKind.HELP, "请联系我")
        state.value = state.value.copy(draft = draft)
        show()
        compose.onNodeWithText(draft.body).assertIsDisplayed()
        compose.onNodeWithText("打开短信").assertIsEnabled()
        compose.onNodeWithText("添加位置").performClick()
        compose.runOnIdle {
            assertEquals(listOf(HomeAction.AddLocation), actions)
            state.value = state.value.copy(draft = draft.copy(location = LocationStatus.SEARCHING))
        }
        compose.onNodeWithText("打开短信").assertIsNotEnabled()
        compose.onNodeWithText("取消定位").performClick()
        compose.runOnIdle {
            assertEquals(HomeAction.RemoveLocation, actions.last())
            state.value = state.value.copy(draft = draft)
        }
        compose.onNodeWithText("打开短信").performClick()
        compose.runOnIdle { assertEquals(HomeAction.OpenSms, actions.last()) }
    }
}
