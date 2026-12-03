package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.AudioTrackItem
import com.example.data.PlaylistEntity
import com.example.ui.theme.BioCyan
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.ElectricMint
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian

@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistEntity>,
    selectedPlaylistId: Long,
    selectedPlaylistTracks: List<AudioTrackItem>,
    allLibraryTracks: List<AudioTrackItem>,
    currentlyPlayingTrackId: Long?,
    isPlaying: Boolean,
    onSelectPlaylist: (Long) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onPlayTrackAt: (Int) -> Unit,
    onImportAudioFiles: () -> Unit,
    onAddTrackToPlaylist: (Long) -> Unit,
    onRemoveTrackFromPlaylist: (Long) -> Unit,
    onMoveTrack: (fromIdx: Int, toIdx: Int) -> Unit,
    onBackToVisualizer: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (onBackToVisualizer != null) {
        BackHandler(onBack = onBackToVisualizer)
    }

    var showCreateDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showLibraryPickerDialog by remember { mutableStateOf(false) }
    var draftName by remember { mutableStateOf("") }

    val selectedPlaylist = playlists.find { it.id == selectedPlaylistId }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Horizontal Playlist Chips + Create New Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            playlists.forEach { playlist ->
                val selected = playlist.id == selectedPlaylistId
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) BioCyan.copy(alpha = 0.18f) else ElevatedPanel)
                        .border(
                            width = 1.dp,
                            color = if (selected) BioCyan else HairlineBorder,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onSelectPlaylist(playlist.id) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("playlist_chip_${playlist.id}")
                ) {
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (selected) BioCyan else TextPrimary
                    )
                }
            }

            // + Nueva Lista
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(ElectricMint.copy(alpha = 0.14f))
                    .border(1.dp, ElectricMint.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .clickable {
                        draftName = ""
                        showCreateDialog = true
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("create_playlist_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.playlist_new),
                    tint = ElectricMint,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.playlist_new),
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricMint
                )
            }
        }

        // Playlist Header Actions (Import audio, Add from library, Rename, Delete)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ConsoleSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ActionPill(
                    icon = Icons.Rounded.FolderOpen,
                    label = stringResource(R.string.action_import_audio),
                    accent = BioCyan,
                    testTag = "playlist_import_audio_button",
                    onClick = onImportAudioFiles
                )
                ActionPill(
                    icon = Icons.Rounded.PlaylistAdd,
                    label = stringResource(R.string.playlist_add_from_library),
                    accent = ElectricMint,
                    testTag = "playlist_add_from_library_button",
                    onClick = { showLibraryPickerDialog = true }
                )
            }

            if (selectedPlaylist != null && !selectedPlaylist.isDefault) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            draftName = selectedPlaylist.name
                            showRenameDialog = true
                        },
                        modifier = Modifier.size(36.dp).testTag("rename_playlist_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.playlist_rename_title),
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { onDeletePlaylist(selectedPlaylist.id) },
                        modifier = Modifier.size(36.dp).testTag("delete_playlist_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.playlist_delete),
                            tint = CoralAlert,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Track List
        if (selectedPlaylistTracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(ConsoleSurface)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LibraryMusic,
                        contentDescription = null,
                        tint = BioCyan,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = stringResource(R.string.playlist_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.playlist_empty_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Button(
                        onClick = { showLibraryPickerDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BioCyan,
                            contentColor = VoidObsidian
                        ),
                        modifier = Modifier.testTag("empty_playlist_add_button")
                    ) {
                        Text(stringResource(R.string.playlist_add_from_library))
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(
                    items = selectedPlaylistTracks,
                    key = { _, item -> item.id }
                ) { index, track ->
                    val isCurrent = track.id == currentlyPlayingTrackId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isCurrent) BioCyan.copy(alpha = 0.12f) else ConsoleSurface)
                            .border(
                                width = 1.dp,
                                color = if (isCurrent) BioCyan else HairlineBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onPlayTrackAt(index) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("track_row_${track.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Index or Playing Indicator
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (isCurrent) BioCyan else ElevatedPanel),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when {
                                    isCurrent && isPlaying -> Icons.Rounded.GraphicEq
                                    isCurrent -> Icons.Rounded.PlayArrow
                                    else -> Icons.Rounded.AudioFile
                                },
                                contentDescription = null,
                                tint = if (isCurrent) VoidObsidian else TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isCurrent) BioCyan else TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${track.artist} • ${formatDurationMs(track.durationMs)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Reorder & Remove controls
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (index > 0) {
                                IconButton(
                                    onClick = { onMoveTrack(index, index - 1) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowUpward,
                                        contentDescription = "Subir pista",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            if (index < selectedPlaylistTracks.lastIndex) {
                                IconButton(
                                    onClick = { onMoveTrack(index, index + 1) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowDownward,
                                        contentDescription = "Bajar pista",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onRemoveTrackFromPlaylist(track.id) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Quitar de la lista",
                                    tint = TextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Create Playlist Dialog
    if (showCreateDialog) {
        PlaylistNameDialog(
            title = stringResource(R.string.playlist_create_title),
            initialValue = draftName,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                onCreatePlaylist(name)
                showCreateDialog = false
            }
        )
    }

    // Rename Playlist Dialog
    if (showRenameDialog && selectedPlaylist != null) {
        PlaylistNameDialog(
            title = stringResource(R.string.playlist_rename_title),
            initialValue = draftName,
            onDismiss = { showRenameDialog = false },
            onConfirm = { name ->
                onRenamePlaylist(selectedPlaylist.id, name)
                showRenameDialog = false
            }
        )
    }

    // Add from Library Dialog
    if (showLibraryPickerDialog) {
        val currentIds = remember(selectedPlaylistTracks) {
            selectedPlaylistTracks.map { it.id }.toSet()
        }
        AlertDialog(
            onDismissRequest = { showLibraryPickerDialog = false },
            containerColor = ConsoleSurface,
            title = {
                Text(
                    text = stringResource(R.string.playlist_add_from_library),
                    color = TextPrimary
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(allLibraryTracks) { _, track ->
                        val alreadyIn = track.id in currentIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(DeepSlate)
                                .clickable(enabled = !alreadyIn) {
                                    onAddTrackToPlaylist(track.id)
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    color = if (alreadyIn) TextMuted else TextPrimary,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artist,
                                    color = TextSecondary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = if (alreadyIn) "En lista" else "+ Agregar",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (alreadyIn) TextMuted else ElectricMint
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLibraryPickerDialog = false }) {
                    Text("Listo", color = BioCyan)
                }
            }
        )
    }
}

@Composable
private fun ActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: androidx.compose.ui.graphics.Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ElevatedPanel)
            .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary
        )
    }
}

@Composable
private fun PlaylistNameDialog(
    title: String,
    initialValue: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ConsoleSurface,
        title = { Text(text = title, color = TextPrimary) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                placeholder = {
                    Text(stringResource(R.string.playlist_name_hint), color = TextMuted)
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = BioCyan,
                    unfocusedBorderColor = HairlineBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }) {
                Text(stringResource(R.string.confirm), color = BioCyan)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), color = TextSecondary)
            }
        }
    )
}
