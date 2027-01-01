package com.example.hp.findyou.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hp.findyou.HomeAction
import com.example.hp.findyou.HomeState
import com.example.hp.findyou.MessageKind
import com.example.hp.findyou.R

@Composable
fun HomeScreen(state: HomeState, onAction: (HomeAction) -> Unit) {
    var privacy by rememberSaveable { mutableStateOf(false) }
    var review by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Column(
            Modifier.safeDrawingPadding().wrapContentWidth()
                .widthIn(max = 568.dp).verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Header { privacy = true }
            ContactCard(state, onAction)
            Heading(R.string.messages, Modifier.padding(top = 4.dp))
            ActionCard(
                R.drawable.fy_help, R.string.help, R.string.help_hint,
                colors.errorContainer, colors.onErrorContainer,
                enabled = !state.loading && !state.readFailed,
            ) { onAction(HomeAction.Write(MessageKind.HELP)) }
            ActionCard(
                R.drawable.fy_safe, R.string.safe, R.string.safe_hint,
                colors.secondaryContainer, colors.onSecondaryContainer,
                enabled = !state.loading && !state.readFailed,
            ) { onAction(HomeAction.Write(MessageKind.SAFE)) }
            HorizontalDivider(color = colors.outline.copy(alpha = 0.3f))
            ActionCard(
                R.drawable.fy_bell, R.string.signal, R.string.signal_hint,
                colors.tertiaryContainer, colors.onTertiaryContainer,
            ) { onAction(HomeAction.StartSignal) }
            TextButton(
                onClick = { review = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.review), fontSize = 17.sp)
            }
        }
    }
    when {
        state.signaling -> SignalDialog { onAction(HomeAction.StopSignal) }
        state.editorOpen -> ContactDialog(state.phone, state.saving, state.saveFailed, onAction)
        state.draft != null -> DraftDialog(state.draft, state.phone.orEmpty(), onAction)
        review -> ReviewDialog(onDismiss = { review = false }, onAction = onAction)
        privacy -> PrivacyDialog { privacy = false }
    }
}

@Composable
private fun Header(onPrivacy: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.fy_launcher), null, Modifier.size(40.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            stringResource(R.string.app_name), Modifier.weight(1f),
            fontSize = 25.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary,
        )
        val label = stringResource(R.string.privacy)
        val large = LocalDensity.current.fontScale > 1.25f
        TextButton(onClick = onPrivacy, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(painterResource(R.drawable.fy_privacy), if (large) label else null)
            if (!large) {
                Spacer(Modifier.width(5.dp))
                Text(label, fontSize = 16.sp)
            }
        }
    }
}

@Composable
private fun ContactCard(state: HomeState, onAction: (HomeAction) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = colors.primaryContainer, contentColor = colors.onPrimaryContainer,
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            when {
                state.loading -> Text(stringResource(R.string.loading), fontSize = 19.sp)
                state.readFailed -> {
                    Heading(R.string.failed)
                    PrimaryButton(R.string.retry) { onAction(HomeAction.RetryLoad) }
                }
                state.phone == null -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Heading(R.string.welcome)
                            Spacer(Modifier.height(6.dp))
                            Text(stringResource(R.string.welcome_hint), fontSize = 17.sp, lineHeight = 25.sp)
                        }
                        House()
                    }
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton(R.string.add_contact, R.drawable.fy_plus) { onAction(HomeAction.EditContact) }
                }
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Heading(R.string.family)
                            TextButton(onClick = { onAction(HomeAction.EditContact) }) {
                                Icon(painterResource(R.drawable.fy_edit), null, Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.edit), fontSize = 18.sp)
                            }
                        }
                        House()
                    }
                    Text(state.phone, fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(14.dp))
                    PrimaryButton(R.string.call, R.drawable.fy_phone) { onAction(HomeAction.Dial) }
                    TextButton(
                        onClick = { onAction(HomeAction.Write(MessageKind.CHECK_IN_REQUEST)) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.request_check_in), fontSize = 18.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.House() {
    if (LocalDensity.current.fontScale <= 1.35f) {
        Image(painterResource(R.drawable.fy_home), null, Modifier.weight(0.84f).heightIn(max = 94.dp))
    }
}

@Composable
internal fun Heading(@StringRes label: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(label), modifier.semantics { heading() },
        fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun ActionCard(
    @DrawableRes icon: Int,
    @StringRes title: Int,
    @StringRes subtitle: Int,
    background: Color,
    foreground: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.semantics { role = Role.Button },
        color = background, contentColor = foreground, shape = RoundedCornerShape(22.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(shape = CircleShape, color = foreground, contentColor = background) {
                Icon(painterResource(icon), null, Modifier.padding(10.dp).size(30.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(stringResource(title), fontSize = 23.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(subtitle), fontSize = 17.sp, lineHeight = 24.sp)
            }
            Icon(painterResource(R.drawable.fy_arrow), null)
        }
    }
}

@Composable
internal fun PrimaryButton(
    @StringRes title: Int,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick, enabled = enabled, shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
        contentPadding = PaddingValues(12.dp),
    ) {
        if (icon != null) {
            Icon(painterResource(icon), null, Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(stringResource(title), fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
    }
}
