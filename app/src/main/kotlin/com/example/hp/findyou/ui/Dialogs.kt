package com.example.hp.findyou.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.hp.findyou.Draft
import com.example.hp.findyou.HomeAction
import com.example.hp.findyou.LocationStatus
import com.example.hp.findyou.MessageKind
import com.example.hp.findyou.R
import com.example.hp.findyou.data.normalizePhone

@Composable
private fun Panel(@StringRes title: Int, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.padding(14.dp).widthIn(max = 500.dp).fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Heading(title)
                content()
            }
        }
    }
}

@Composable
private fun LinkButton(
    @StringRes label: Int,
    enabled: Boolean = true,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    TextButton(
        onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = if (destructive) colors.error else colors.primary),
    ) {
        Text(stringResource(label), fontSize = 18.sp, lineHeight = 25.sp)
    }
}

@Composable
internal fun ReviewDialog(onDismiss: () -> Unit, onAction: (HomeAction) -> Unit) {
    Panel(R.string.review, onDismiss) {
        Text(stringResource(R.string.review_hint), fontSize = 18.sp, lineHeight = 27.sp)
        PrimaryButton(R.string.view_calls) { onAction(HomeAction.ViewCalls) }
        PrimaryButton(R.string.view_messages) { onAction(HomeAction.ViewMessages) }
        LinkButton(R.string.cancel, onClick = onDismiss)
    }
}

@Composable
internal fun PrivacyDialog(onDismiss: () -> Unit) {
    Panel(R.string.privacy, onDismiss) {
        Text(stringResource(R.string.privacy_details), fontSize = 18.sp, lineHeight = 27.sp)
        PrimaryButton(R.string.ok, onClick = onDismiss)
    }
}

@Composable
internal fun SignalDialog(onStop: () -> Unit) {
    Panel(R.string.signaling, onStop) {
        PrimaryButton(R.string.stop, R.drawable.fy_bell, onClick = onStop)
        Text(stringResource(R.string.signal_timeout), fontSize = 17.sp, lineHeight = 25.sp)
    }
}

@Composable
private fun ContactError(@StringRes label: Int) {
    Text(
        stringResource(label),
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.error, fontSize = 17.sp, lineHeight = 25.sp,
    )
}

@Composable
internal fun ContactDialog(
    phone: String?,
    saving: Boolean,
    saveFailed: Boolean,
    onAction: (HomeAction) -> Unit,
) {
    var number by rememberSaveable(phone) { mutableStateOf(phone.orEmpty()) }
    var invalid by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }

    fun dismiss() {
        if (saving) return
        if (deleting) deleting = false else onAction(HomeAction.CloseEditor)
    }

    fun save() {
        if (saving) return
        invalid = normalizePhone(number) == null
        if (!invalid) onAction(HomeAction.SaveContact(number))
    }

    if (deleting && phone != null) {
        Panel(R.string.confirm_delete, ::dismiss) {
            Text(stringResource(R.string.delete_hint, phone), fontSize = 18.sp, lineHeight = 27.sp)
            if (saveFailed) ContactError(R.string.save_failed)
            PrimaryButton(R.string.cancel, enabled = !saving, onClick = ::dismiss)
            LinkButton(R.string.delete, enabled = !saving, destructive = true) {
                onAction(HomeAction.DeleteContact)
            }
        }
        return
    }
    Panel(if (phone == null) R.string.add_contact else R.string.edit_contact, ::dismiss) {
        OutlinedTextField(
            value = number,
            onValueChange = {
                if (it.length <= 128) number = it
                invalid = false
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !saving,
            label = { Text(stringResource(R.string.phone)) },
            textStyle = MaterialTheme.typography.titleLarge,
            singleLine = true,
            isError = invalid,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }),
        )
        when {
            invalid -> ContactError(R.string.bad_number)
            saveFailed -> ContactError(R.string.save_failed)
        }
        PrimaryButton(if (saving) R.string.saving else R.string.save, enabled = !saving, onClick = ::save)
        LinkButton(R.string.cancel, enabled = !saving, onClick = ::dismiss)
        if (phone != null) {
            LinkButton(R.string.delete, enabled = !saving, destructive = true) { deleting = true }
        }
    }
}

@Composable
internal fun DraftDialog(draft: Draft, phone: String, onAction: (HomeAction) -> Unit) {
    val dismiss = { onAction(HomeAction.CloseDraft) }
    Panel(R.string.sms_preview, dismiss) {
        Text(stringResource(R.string.recipient, phone), fontSize = 18.sp, lineHeight = 26.sp)
        Surface(
            Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Text(
                draft.body, Modifier.padding(14.dp).semantics { liveRegion = LiveRegionMode.Polite },
                fontSize = 19.sp, lineHeight = 28.sp,
            )
        }
        if (draft.kind == MessageKind.CHECK_IN_REQUEST) {
            Text(stringResource(R.string.request_hint), fontSize = 17.sp, lineHeight = 25.sp)
        } else {
            LocationOptions(draft.location, onAction)
        }
        HorizontalDivider()
        Text(stringResource(R.string.sms_hint), fontSize = 17.sp, lineHeight = 25.sp)
        PrimaryButton(R.string.open_sms, enabled = !draft.busy) { onAction(HomeAction.OpenSms) }
        LinkButton(R.string.cancel, onClick = dismiss)
    }
}

@Composable
private fun LocationOptions(status: LocationStatus, onAction: (HomeAction) -> Unit) {
    val hint = when (status) {
        LocationStatus.NONE -> R.string.location_hint
        LocationStatus.REQUESTING -> R.string.requesting
        LocationStatus.SEARCHING -> R.string.searching
        LocationStatus.DENIED -> R.string.denied
        LocationStatus.DISABLED -> R.string.disabled
        LocationStatus.UNAVAILABLE -> R.string.unavailable
        LocationStatus.EXPIRED -> R.string.expired
        LocationStatus.READY -> null
    }
    if (hint != null) {
        Text(
            stringResource(hint), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            fontSize = 17.sp, lineHeight = 25.sp,
        )
    }
    if (status == LocationStatus.DENIED || status == LocationStatus.DISABLED) {
        LinkButton(R.string.settings) { onAction(HomeAction.OpenSettings) }
    }
    val (label, action) = when (status) {
        LocationStatus.NONE -> R.string.add_location to HomeAction.AddLocation
        LocationStatus.READY -> R.string.remove_location to HomeAction.RemoveLocation
        LocationStatus.REQUESTING, LocationStatus.SEARCHING -> R.string.cancel_location to HomeAction.RemoveLocation
        else -> R.string.retry_location to HomeAction.AddLocation
    }
    OutlinedButton(
        onClick = { onAction(action) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Icon(painterResource(R.drawable.fy_pin), null)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(label), fontSize = 18.sp, lineHeight = 25.sp)
    }
}
