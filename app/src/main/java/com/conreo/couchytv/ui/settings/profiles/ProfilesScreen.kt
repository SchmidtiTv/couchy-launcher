package com.conreo.couchytv.ui.settings.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import com.conreo.couchytv.R
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.LocalProfile
import com.conreo.couchytv.data.LocalProfiles
import com.conreo.couchytv.ui.settings.components.CheckMark
import com.conreo.couchytv.ui.settings.components.ConfirmSettingsDialog
import com.conreo.couchytv.ui.settings.components.SettingsItem
import com.conreo.couchytv.ui.settings.components.initialFocus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun ProfilesScreen(store: ConfigStore, onSwitched: () -> Unit) {
    val state by store.state.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<LocalProfile?>(null) }
    var deleting by remember { mutableStateOf<LocalProfile?>(null) }
    var failed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val directory = state?.profiles

    fun act(action: suspend () -> Unit, done: () -> Unit = {}) {
        if (busy) return
        busy = true
        scope.launch {
            try { action(); failed = false; done() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { failed = true }
            finally { busy = false }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.profiles_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.profiles_notice), style = MaterialTheme.typography.bodySmall)
        if (failed || (state != null && directory == null)) Text(stringResource(R.string.profile_action_failed), color = MaterialTheme.colorScheme.error)
        if (directory != null) {
            val first = initialFocus()
            directory.entries.forEachIndexed { index, p ->
                SettingsItem(
                    modifier = if (index == 0) Modifier.focusRequester(first) else Modifier,
                    enabled = !busy,
                    selected = p.id == directory.activeId,
                    onClick = { if (p.id != directory.activeId) act({ store.switchProfile(p.id) }, onSwitched) },
                    headlineContent = { Text(p.name) },
                    leadingContent = { ProfileAvatar(p.name, p.avatar, 36.dp) },
                    trailingContent = { CheckMark(p.id == directory.activeId) },
                )
            }
            SettingsItem(enabled = !busy && directory.entries.size < LocalProfiles.MAX_PROFILES,
                onClick = { failed = false; creating = true }, headlineContent = { Text(stringResource(R.string.profile_add)) })
            val active = directory.entries.first { it.id == directory.activeId }
            SettingsItem(enabled = !busy, onClick = { failed = false; editing = active },
                headlineContent = { Text(stringResource(R.string.profile_edit)) })
            directory.entries.filter { it.id != "default" && it.id != directory.activeId }.forEach { p ->
                SettingsItem(enabled = !busy, onClick = { deleting = p },
                    headlineContent = { Text(stringResource(R.string.profile_delete_named, p.name)) })
            }
        }
    }

    if (creating || editing != null) ProfileDialog(
        initialName = editing?.name.orEmpty(), initialAvatar = editing?.avatar.orEmpty(),
        creating = creating, busy = busy, failed = failed,
        names = directory?.entries.orEmpty().filter { it.id != editing?.id }.map { it.name },
        onDismiss = { creating = false; editing = null },
        onSave = { name, avatar, easy ->
            val id = editing?.id
            act({ if (id == null) store.createProfile(name, avatar, easy) else store.editProfile(id, name, avatar) }) {
                creating = false; editing = null
            }
        },
    )
    deleting?.let { profile ->
        ConfirmSettingsDialog(
            title = stringResource(R.string.profile_delete_named, profile.name),
            body = stringResource(R.string.profile_delete_notice),
            confirm = stringResource(R.string.profile_delete),
            onCancel = { deleting = null },
            onConfirm = { act({ store.deleteProfile(profile.id) }) { deleting = null } },
        )
    }
}

@Composable
private fun ProfileDialog(
    initialName: String, initialAvatar: String, creating: Boolean, busy: Boolean, failed: Boolean, names: List<String>,
    onDismiss: () -> Unit, onSave: (name: String, avatar: String, easyView: Boolean) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var avatar by remember { mutableStateOf(initialAvatar) }
    var picking by remember { mutableStateOf(false) }
    var easy by remember { mutableStateOf(false) }
    val clean = name.trim()
    val valid = LocalProfiles.validName(clean) && names.none { it.equals(clean, ignoreCase = true) }
    // Back from the picker returns to the form; the picker replaces the form instead of stacking a second dialog.
    Dialog(onDismissRequest = { if (picking) picking = false else onDismiss() }) {
        Surface(shape = RoundedCornerShape(28.dp), colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)) {
            Box(Modifier.width(520.dp).padding(horizontal = 32.dp, vertical = 28.dp)) {
                if (picking) EmojiPickerPanel(
                    current = avatar,
                    onPick = { avatar = it; picking = false },
                    onCancel = { picking = false },
                ) else ProfileForm(
                    title = stringResource(if (creating) R.string.profile_add else R.string.profile_edit),
                    name = name, onName = { name = it }, avatar = avatar,
                    nameError = !valid && clean.isNotEmpty(), failed = failed, busy = busy,
                    easy = if (creating) easy else null, onEasy = { easy = !easy },
                    onPickAvatar = { picking = true }, canSave = valid,
                    onCancel = onDismiss, onSave = { onSave(clean, avatar, easy) },
                )
            }
        }
    }
}

@Composable
private fun ProfileForm(
    title: String, name: String, onName: (String) -> Unit, avatar: String, nameError: Boolean, failed: Boolean, busy: Boolean,
    easy: Boolean?, onEasy: () -> Unit, onPickAvatar: () -> Unit, canSave: Boolean, onCancel: () -> Unit, onSave: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(24.dp))
        AvatarButton(name.trim(), avatar, enabled = !busy, onClick = onPickAvatar, modifier = Modifier.focusRequester(initialFocus()))
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.profile_avatar), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
        Spacer(Modifier.height(24.dp))
        val nameLabel = stringResource(R.string.profile_name)
        BasicTextField(
            value = name, onValueChange = { if (it.length <= 32 && it.none(Char::isISOControl)) onName(it) },
            singleLine = true, enabled = !busy,
            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp, textAlign = TextAlign.Center),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.Center) {
                    if (name.isEmpty()) Text(nameLabel, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                    field()
                }
            },
            modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp).semantics { contentDescription = nameLabel }
                .leaveOnDownKey(focusManager),
        )
        if (nameError) Notice(stringResource(R.string.profile_name_invalid), MaterialTheme.colorScheme.error)
        if (failed) Notice(stringResource(R.string.profile_action_failed), MaterialTheme.colorScheme.error)
        if (easy != null) {
            Spacer(Modifier.height(16.dp))
            SettingsItem(selected = easy, enabled = !busy, onClick = onEasy,
                headlineContent = { Text(stringResource(R.string.profile_easy)) }, trailingContent = { CheckMark(easy) })
            Notice(stringResource(R.string.profile_copy_notice), MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
        }
        Spacer(Modifier.height(28.dp))
        DialogButtons(
            cancel = stringResource(android.R.string.cancel), onCancel = onCancel, cancelEnabled = !busy,
            confirm = stringResource(R.string.save), onConfirm = onSave, confirmEnabled = canSave && !busy,
        )
    }
}

@Composable
private fun Notice(text: String, color: Color) {
    Spacer(Modifier.height(8.dp))
    Text(text, style = MaterialTheme.typography.bodySmall, color = color, textAlign = TextAlign.Center)
}

private fun Modifier.leaveOnDownKey(focusManager: FocusManager) = onPreviewKeyEvent { event ->
    if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
        focusManager.moveFocus(FocusDirection.Down)
        true
    } else false
}
