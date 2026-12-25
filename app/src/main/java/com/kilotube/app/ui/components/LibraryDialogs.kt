package com.kilotube.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kilotube.app.data.LibraryStore
import com.kilotube.app.data.LibraryTab
import com.kilotube.app.data.LocalAppStrings
import com.kilotube.app.data.PlaylistPrivacy
import com.kilotube.app.data.SessionManager
import com.kilotube.app.data.localizedLabel
import kotlinx.coroutines.launch

@Composable
fun PlaylistFormDialog(
    dialogTitle: String,
    confirmLabel: String,
    initialTitle: String = "",
    initialDescription: String = "",
    initialPrivacy: PlaylistPrivacy = PlaylistPrivacy.PRIVATE,
    showDescription: Boolean = true,
    isBusy: Boolean = false,
    errorText: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (title: String, description: String, privacy: PlaylistPrivacy) -> Unit
) {
    val s = LocalAppStrings.current
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }
    var description by remember(initialDescription) { mutableStateOf(initialDescription) }
    var privacy by remember(initialPrivacy) { mutableStateOf(initialPrivacy) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text(dialogTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(s.playlistName) },
                    singleLine = true,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth()
                )
                if (showDescription) {
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(s.playlistDescOptional) },
                        maxLines = 2,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text(
                    text = s.privacy,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    PlaylistPrivacy.entries.forEach { option ->
                        FilterChip(
                            selected = privacy == option,
                            onClick = { if (!isBusy) privacy = option },
                            label = {
                                Text(
                                    text = option.localizedLabel(s),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }
                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title.trim(), description.trim(), privacy) },
                enabled = !isBusy && title.isNotBlank()
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text(s.cancel)
            }
        }
    )
}

@Composable
fun DeletePlaylistConfirmDialog(
    playlistTitle: String,
    isBusy: Boolean = false,
    errorText: String? = null,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val s = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text(s.deletePlaylistTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${s.deletePlaylistBodyPrefix}$playlistTitle${s.deletePlaylistBodySuffix}",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onError
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(s.delete)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text(s.cancel)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveToPlaylistSheet(
    videoId: String,
    videoTitle: String? = null,
    onDismiss: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val session by SessionManager.session.collectAsState()
    val libState by LibraryStore.state.collectAsState()
    var showCreateDialog by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var createError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(session.isLoggedIn, session.cookies) {
        if (session.isLoggedIn) {
            LibraryStore.ensureLoaded(session, LibraryTab.PLAYLISTS, forceRefresh = false)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = s.saveToPlaylist,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (!videoTitle.isNullOrBlank()) {
                        Text(
                            text = videoTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isBusy) {
                        createError = null
                        showCreateDialog = true
                    }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AnimatedPlusIcon(
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    rotated = showCreateDialog
                )
                Text(
                    text = s.createNewPlaylist,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isBusy) {
                        isBusy = true
                        scope.launch {
                            LibraryStore.addVideoToPlaylist(session, "WL", videoId)
                                .onSuccess {
                                    isBusy = false
                                    onDismiss()
                                    onFeedback("+ ${s.libWatchLater}")
                                }
                                .onFailure { err ->
                                    isBusy = false
                                    onFeedback(err.localizedMessage ?: "Error")
                                }
                        }
                    }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AnimatedPopIcon(imageVector = Icons.Rounded.WatchLater, contentDescription = null, size = 22.dp)
                Column {
                    Text(s.libWatchLater, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = s.privacyPrivate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val customPlaylists = libState.playlists.filterNot { it.isSystemPlaylist }
            if (libState.isLoading && customPlaylists.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        text = s.loadingPlaylists,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().height((customPlaylists.size.coerceAtMost(5) * 56).dp)) {
                    items(customPlaylists, key = { it.playlistId }) { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isBusy) {
                                    isBusy = true
                                    scope.launch {
                                        LibraryStore.addVideoToPlaylist(session, pl.cleanId, videoId)
                                            .onSuccess {
                                                isBusy = false
                                                onDismiss()
                                                onFeedback("+ \"${pl.title}\"")
                                            }
                                            .onFailure { err ->
                                                isBusy = false
                                                onFeedback(err.localizedMessage ?: "Error")
                                            }
                                    }
                                }
                                .padding(horizontal = 20.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay, contentDescription = null)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pl.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = pl.privacy.localizedLabel(s) + (pl.videoCountText?.let { " • $it" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        PlaylistFormDialog(
            dialogTitle = s.createNewPlaylist,
            confirmLabel = s.createAndSave,
            isBusy = isBusy,
            errorText = createError,
            onDismiss = { if (!isBusy) showCreateDialog = false },
            onConfirm = { title, desc, privacy ->
                isBusy = true
                createError = null
                scope.launch {
                    LibraryStore.createPlaylist(
                        session = session,
                        title = title,
                        privacy = privacy,
                        description = desc,
                        initialVideoIds = listOf(videoId)
                    ).onSuccess {
                        isBusy = false
                        showCreateDialog = false
                        onDismiss()
                        onFeedback("\"$title\" ${s.playlistCreated}")
                    }.onFailure { err ->
                        isBusy = false
                        createError = err.localizedMessage ?: "Error"
                    }
                }
            }
        )
    }
}
