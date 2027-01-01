package com.example.hp.findyou

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hp.findyou.data.ContactRepository
import com.example.hp.findyou.data.normalizePhone
import com.example.hp.findyou.device.AttentionSignal
import com.example.hp.findyou.device.LocationResult
import com.example.hp.findyou.device.LocationSource
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** All user actions and device callbacks are serialized on the main thread. */
class HomeViewModel(
    private val contacts: ContactRepository,
    private val location: LocationSource,
    private val signal: AttentionSignal,
    private val message: (MessageKind, LocationResult.Fix?) -> String,
) : ViewModel() {
    private val mutableState = MutableStateFlow(HomeState())
    val state = mutableState.asStateFlow()
    private var contactJob: Job? = null
    private var locationJob: Job? = null
    private var signalJob: Job? = null

    init {
        loadContact()
    }

    fun loadContact() {
        if (contactJob?.isActive == true) return
        mutableState.update { it.copy(loading = true, readFailed = false) }
        contactJob = viewModelScope.launch {
            contacts.phone.catch { failure ->
                if (failure !is IOException) throw failure
                closeDraft()
                mutableState.update {
                    it.copy(loading = false, readFailed = true, phone = null, editorOpen = false)
                }
            }.collect { number ->
                // Never transfer a draft, especially an attached fix, to a new recipient.
                if (number != state.value.phone) closeDraft()
                mutableState.update { it.copy(loading = false, phone = number) }
            }
        }
    }

    fun editContact() {
        if (state.value.loading || state.value.readFailed) return
        closeDraft()
        mutableState.update { it.copy(editorOpen = true, saveFailed = false) }
    }

    fun closeEditor() {
        if (!state.value.saving) mutableState.update { it.copy(editorOpen = false, saveFailed = false) }
    }

    fun saveContact(input: String) {
        val phone = normalizePhone(input) ?: return
        updateContact(phone)
    }

    fun deleteContact() = updateContact(null)

    private fun updateContact(phone: String?) {
        if (!state.value.editorOpen || state.value.saving) return
        mutableState.update { it.copy(saving = true, saveFailed = false) }
        viewModelScope.launch {
            try {
                if (phone == null) contacts.delete() else contacts.save(phone)
                mutableState.update { it.copy(saving = false, editorOpen = false, phone = phone) }
            } catch (_: IOException) {
                mutableState.update { it.copy(saving = false, saveFailed = true) }
            }
        }
    }

    fun write(kind: MessageKind) {
        if (state.value.phone == null) return editContact()
        closeDraft()
        mutableState.update { it.copy(draft = Draft(kind, message(kind, null))) }
    }

    fun closeDraft() {
        locationJob?.cancel()
        mutableState.update { it.copy(draft = null) }
    }

    /** The Activity requests permission only following an explicit tap, never upon collection. */
    fun beginLocationRequest(): Boolean {
        val draft = state.value.draft ?: return false
        if (draft.kind == MessageKind.CHECK_IN_REQUEST || draft.busy ||
            draft.location == LocationStatus.READY
        ) return false
        setLocation(LocationStatus.REQUESTING)
        return true
    }

    fun onLocationPermission(granted: Boolean) {
        if (state.value.draft?.location != LocationStatus.REQUESTING) return
        if (!granted) return setLocation(LocationStatus.DENIED)
        setLocation(LocationStatus.SEARCHING)
        locationJob = viewModelScope.launch {
            val result = location.current()
            ensureActive()
            when (result) {
                LocationResult.Denied -> setLocation(LocationStatus.DENIED)
                LocationResult.Disabled -> setLocation(LocationStatus.DISABLED)
                LocationResult.Unavailable -> setLocation(LocationStatus.UNAVAILABLE)
                is LocationResult.Fix -> {
                    setLocation(LocationStatus.READY, result)
                    delay(2 * 60_000L)
                    setLocation(LocationStatus.EXPIRED)
                }
            }
        }
    }

    private fun setLocation(status: LocationStatus, fix: LocationResult.Fix? = null) {
        mutableState.update { state ->
            state.copy(draft = state.draft?.let { Draft(it.kind, message(it.kind, fix), status) })
        }
    }

    fun removeLocation() {
        locationJob?.cancel()
        setLocation(LocationStatus.NONE)
    }

    fun startSignal(): Boolean {
        if (state.value.signaling) return true
        if (!signal.start()) return false
        mutableState.update { it.copy(signaling = true) }
        signalJob = viewModelScope.launch {
            delay(10_000L)
            stopSignal()
        }
        return true
    }

    fun stopSignal() {
        signalJob?.cancel()
        if (state.value.signaling) {
            signal.stop()
            mutableState.update { it.copy(signaling = false) }
        }
    }

    fun onBackground() {
        stopSignal()
        val draft = state.value.draft ?: return
        if (draft.busy || draft.location == LocationStatus.READY) {
            locationJob?.cancel()
            setLocation(if (draft.busy) LocationStatus.NONE else LocationStatus.EXPIRED)
        }
    }

    override fun onCleared() {
        stopSignal()
    }
}
