package com.example.hp.findyou

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.hp.findyou.data.ContactRepository
import com.example.hp.findyou.device.AttentionSignal
import com.example.hp.findyou.device.LocationResult
import com.example.hp.findyou.device.LocationSource
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val contacts = Contacts()
    private val signal = Signal()
    private val result = CompletableDeferred<LocationResult>()
    private var requests = 0
    private var pending = 0
    private val location = object : LocationSource {
        override suspend fun current(): LocationResult {
            requests++
            pending++
            try {
                return result.await()
            } finally {
                pending--
            }
        }
    }
    private lateinit var model: HomeViewModel
    private val state get() = model.state.value

    private fun homeTest(failRead: Boolean = false, block: suspend TestScope.() -> Unit) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        try {
            contacts.fail = failRead
            val factory = viewModelFactory {
                initializer {
                    HomeViewModel(contacts, location, signal) { kind, fix ->
                        if (fix == null) kind.name else "${kind.name}: ${fix.latitude}, ${fix.longitude}"
                    }
                }
            }
            model = ViewModelProvider.create(store, factory)[HomeViewModel::class]
            runCurrent()
            block()
        } finally {
            store.clear()
            Dispatchers.resetMain()
        }
    }

    @Test fun contactReadErrorCanBeRetriedAndIsDistinctFromMissingContact() = homeTest(failRead = true) {
        assertTrue(state.readFailed)
        model.write(MessageKind.HELP)
        assertFalse(state.editorOpen)
        assertNull(state.draft)
        contacts.fail = false
        contacts.value.value = null
        model.loadContact()
        runCurrent()
        assertEquals(HomeState(loading = false), state)
        model.write(MessageKind.HELP)
        assertTrue(state.editorOpen)
        model.saveContact("138 0013 8000")
        runCurrent()
        assertEquals("13800138000", state.phone)
        assertFalse(state.editorOpen)
        assertNull(state.draft)
    }

    @Test fun invalidOrFailedChangesNeverReplaceTheTrustedRecipient() = homeTest {
        model.editContact()
        model.saveContact("13800138000#")
        runCurrent()
        assertEquals(0, contacts.writes)
        contacts.fail = true
        model.saveContact("+14155550101")
        model.deleteContact()
        assertTrue(state.saving)
        runCurrent()
        assertTrue(state.editorOpen)
        assertTrue(state.saveFailed)
        assertEquals("13800138000", state.phone)
        assertEquals(1, contacts.writes)
        contacts.fail = false
        model.deleteContact()
        runCurrent()
        assertEquals(HomeState(loading = false), state)
    }

    @Test fun onlyAnExplicitRequestAndPermissionStartLocation() = homeTest {
        assertFalse(model.beginLocationRequest())
        model.write(MessageKind.SAFE)
        model.onLocationPermission(true)
        runCurrent()
        assertEquals(0, requests)
        assertTrue(model.beginLocationRequest())
        assertFalse(model.beginLocationRequest())
        model.onLocationPermission(false)
        runCurrent()
        assertEquals(0, requests)
        assertEquals(Draft(MessageKind.SAFE, "SAFE", LocationStatus.DENIED), state.draft)
        assertTrue(model.beginLocationRequest())
        model.closeDraft()
        model.onLocationPermission(true)
        runCurrent()
        assertEquals(0, requests)
        assertNull(state.draft)
    }

    @Test fun askingForACheckInNeverRequestsTheSendersLocation() = homeTest {
        model.write(MessageKind.CHECK_IN_REQUEST)
        assertFalse(model.beginLocationRequest())
        model.onLocationPermission(true)
        runCurrent()
        assertEquals(0, requests)
        assertEquals(LocationStatus.NONE, state.draft?.location)
    }

    @Test fun deletingALocationOrClosingThePreviewCancelsTheFix() = homeTest {
        model.write(MessageKind.HELP)
        model.beginLocationRequest()
        model.onLocationPermission(true)
        runCurrent()
        assertEquals(1, pending)
        assertTrue(requireNotNull(state.draft).busy)
        model.removeLocation()
        runCurrent()
        assertEquals(0, pending)
        assertEquals(Draft(MessageKind.HELP, "HELP"), state.draft)
        model.beginLocationRequest()
        model.onLocationPermission(true)
        runCurrent()
        assertEquals(1, pending)
        model.closeDraft()
        result.complete(LocationResult.Fix(10.0, 20.0, 100))
        runCurrent()
        assertEquals(0, pending)
        assertNull(state.draft)
    }

    @Test fun backgroundingAnActiveSearchCancelsItWithoutAttachingALateResult() = homeTest {
        model.write(MessageKind.SAFE)
        model.beginLocationRequest()
        model.onLocationPermission(true)
        runCurrent()
        assertEquals(1, pending)
        model.onBackground()
        result.complete(LocationResult.Fix(25.0, 110.0, 250))
        runCurrent()
        assertEquals(0, pending)
        assertEquals(Draft(MessageKind.SAFE, "SAFE"), state.draft)
    }

    @Test fun failedLocationDoesNotBlockAnUnlocatedHelpMessage() = homeTest {
        model.write(MessageKind.HELP)
        model.beginLocationRequest()
        model.onLocationPermission(true)
        result.complete(LocationResult.Unavailable)
        runCurrent()
        assertEquals(Draft(MessageKind.HELP, "HELP", LocationStatus.UNAVAILABLE), state.draft)
        assertFalse(requireNotNull(state.draft).busy)
    }

    @Test fun coordinatesExpireAndAreNeverReusedAcrossRecipients() = homeTest {
        result.complete(LocationResult.Fix(10.0, 20.0, 100))
        model.write(MessageKind.HELP)
        model.beginLocationRequest()
        model.onLocationPermission(true)
        runCurrent()
        assertEquals(Draft(MessageKind.HELP, "HELP: 10.0, 20.0", LocationStatus.READY), state.draft)
        advanceTimeBy(120_000L)
        runCurrent()
        assertEquals(Draft(MessageKind.HELP, "HELP", LocationStatus.EXPIRED), state.draft)
        model.beginLocationRequest()
        model.onLocationPermission(true)
        runCurrent()
        assertEquals(LocationStatus.READY, state.draft?.location)
        contacts.value.value = "+14155550101"
        runCurrent()
        assertNull(state.draft)
        model.write(MessageKind.SAFE)
        assertEquals(Draft(MessageKind.SAFE, "SAFE"), state.draft)
    }

    @Test fun leavingTheScreenStopsSignalAndRemovesLocation() = homeTest {
        result.complete(LocationResult.Fix(10.0, 20.0, null))
        model.write(MessageKind.SAFE)
        model.beginLocationRequest()
        model.onLocationPermission(true)
        runCurrent()
        assertEquals(LocationStatus.READY, state.draft?.location)
        model.onBackground()
        assertEquals(Draft(MessageKind.SAFE, "SAFE", LocationStatus.EXPIRED), state.draft)
        model.closeDraft()
        model.startSignal()
        model.onBackground()
        assertEquals(1, signal.stops)
        assertFalse(state.signaling)
    }

    @Test fun signalCanFailStopManuallyOrTimeOutAfterTenSeconds() = homeTest {
        signal.available = false
        assertFalse(model.startSignal())
        assertFalse(state.signaling)
        signal.available = true
        assertTrue(model.startSignal())
        advanceTimeBy(1_000L)
        model.stopSignal()
        assertEquals(1, signal.stops)
        assertFalse(state.signaling)
        model.startSignal()
        advanceTimeBy(9_999L)
        assertTrue(state.signaling)
        advanceTimeBy(1L)
        runCurrent()
        assertFalse(state.signaling)
        model.stopSignal() // A late tap on the dismissed dialog must not restart the signal.
        assertFalse(state.signaling)
        assertEquals(2, signal.stops)
    }

    private class Signal : AttentionSignal {
        var available = true
        var stops = 0
        override fun start() = available
        override fun stop() { stops++ }
    }

    private class Contacts : ContactRepository {
        val value = MutableStateFlow<String?>("13800138000")
        var fail = false
        var writes = 0
        override val phone = flow {
            if (fail) throw IOException()
            emitAll(value)
        }

        override suspend fun save(input: String) = write(input)
        override suspend fun delete() = write(null)
        private fun write(phone: String?) {
            writes++
            if (fail) throw IOException()
            value.value = phone
        }
    }
}
