package com.example.hp.findyou

enum class MessageKind { HELP, SAFE, CHECK_IN_REQUEST }

enum class LocationStatus {
    NONE, REQUESTING, SEARCHING, READY, DENIED, DISABLED, UNAVAILABLE, EXPIRED
}

data class Draft(
    val kind: MessageKind,
    val body: String,
    val location: LocationStatus = LocationStatus.NONE,
) {
    val busy: Boolean get() = location == LocationStatus.REQUESTING || location == LocationStatus.SEARCHING
}

data class HomeState(
    val loading: Boolean = true,
    val readFailed: Boolean = false,
    val phone: String? = null,
    val editorOpen: Boolean = false,
    val saving: Boolean = false,
    val saveFailed: Boolean = false,
    val draft: Draft? = null,
    val signaling: Boolean = false,
)

sealed interface HomeAction {
    data object EditContact : HomeAction
    data object CloseEditor : HomeAction
    data class SaveContact(val input: String) : HomeAction
    data object DeleteContact : HomeAction
    data object RetryLoad : HomeAction
    data object Dial : HomeAction
    data object ViewCalls : HomeAction
    data object ViewMessages : HomeAction
    data class Write(val kind: MessageKind) : HomeAction
    data object CloseDraft : HomeAction
    data object AddLocation : HomeAction
    data object RemoveLocation : HomeAction
    data object OpenSettings : HomeAction
    data object OpenSms : HomeAction
    data object StartSignal : HomeAction
    data object StopSignal : HomeAction
}
