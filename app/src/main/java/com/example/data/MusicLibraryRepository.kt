package com.example.data

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.audio.AudioTrackItem
import com.example.audio.SynthTrackGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class MusicLibraryRepository(
    private val context: Context,
    private val dao: LifeBeatDao
) {
    val allTracks: Flow<List<AudioTrackItem>> = dao.observeAllTracks().map { list ->
        list.map { it.toAudioTrackItem() }
    }

    val allPlaylists: Flow<List<PlaylistEntity>> = dao.observeAllPlaylists()

    val allEqPresets: Flow<List<EqPresetEntity>> = dao.observeAllEqPresets()

    fun observePlaylistTracks(playlistId: Long): Flow<List<AudioTrackItem>> =
        dao.observeTracksForPlaylist(playlistId).map { list ->
            list.map { it.toAudioTrackItem() }
        }

    suspend fun initializeDefaults(): Long = withContext(Dispatchers.IO) {
        // Seed built-in EQ presets if empty
        if (dao.getEqPresetCount() == 0) {
            dao.insertEqPresets(
                listOf(
                    EqPresetEntity(name = "Plano", band0Db = 0f, band1Db = 0f, band2Db = 0f, band3Db = 0f, band4Db = 0f, preampDb = 0f, isBuiltIn = true),
                    EqPresetEntity(name = "Graves+", band0Db = 6.5f, band1Db = 4.0f, band2Db = 0.0f, band3Db = 1.5f, band4Db = 2.0f, preampDb = -1.5f, isBuiltIn = true),
                    EqPresetEntity(name = "Electrónica", band0Db = 5.0f, band1Db = 2.5f, band2Db = -1.5f, band3Db = 3.5f, band4Db = 5.0f, preampDb = -1.0f, isBuiltIn = true),
                    EqPresetEntity(name = "Vocal", band0Db = -2.5f, band1Db = 1.0f, band2Db = 4.5f, band3Db = 3.5f, band4Db = 1.5f, preampDb = 0f, isBuiltIn = true),
                    EqPresetEntity(name = "Vida Nocturna", band0Db = 4.0f, band1Db = 1.5f, band2Db = -2.5f, band3Db = 2.5f, band4Db = 6.0f, preampDb = -1.0f, isBuiltIn = true)
                )
            )
        }

        // Generate built-in playable synth tracks
        val builtInSpecs = SynthTrackGenerator.ensureBuiltInTracks(context)
        val insertedTrackIds = mutableListOf<Long>()
        for (spec in builtInSpecs) {
            val existing = dao.getTrackByUri(spec.uriString)
            if (existing != null) {
                insertedTrackIds.add(existing.id)
            } else {
                val id = dao.insertTrack(
                    TrackEntity(
                        title = spec.title,
                        artist = spec.artist,
                        uriString = spec.uriString,
                        durationMs = spec.durationMs,
                        isBuiltIn = true
                    )
                )
                if (id > 0L) {
                    insertedTrackIds.add(id)
                } else {
                    dao.getTrackByUri(spec.uriString)?.let { insertedTrackIds.add(it.id) }
                }
            }
        }

        // Ensure default playlist exists and has the built-in tracks on first run
        val existingPlaylists = dao.getPlaylistCount()
        if (existingPlaylists == 0) {
            val defaultPlaylistId = dao.insertPlaylist(
                PlaylistEntity(
                    name = "Laboratorio Conway",
                    isDefault = true
                )
            )
            insertedTrackIds.forEachIndexed { idx, trackId ->
                dao.insertPlaylistTrack(
                    PlaylistTrackCrossRef(
                        playlistId = defaultPlaylistId,
                        trackId = trackId,
                        position = idx
                    )
                )
            }
            return@withContext defaultPlaylistId
        }
        return@withContext 1L
    }

    suspend fun createPlaylist(name: String): Long {
        val clean = name.trim().ifEmpty { "Nueva Lista" }
        return dao.insertPlaylist(PlaylistEntity(name = clean, isDefault = false))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val clean = newName.trim()
        if (clean.isNotEmpty()) {
            dao.renamePlaylist(playlistId, clean)
        }
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylist(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
        val nextPos = dao.getMaxPositionInPlaylist(playlistId) + 1
        dao.insertPlaylistTrack(
            PlaylistTrackCrossRef(
                playlistId = playlistId,
                trackId = trackId,
                position = nextPos
            )
        )
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        dao.removeTrackFromPlaylist(playlistId, trackId)
    }

    suspend fun moveTrackInPlaylist(playlistId: Long, tracks: List<AudioTrackItem>, fromIdx: Int, toIdx: Int) {
        if (fromIdx !in tracks.indices || toIdx !in tracks.indices || fromIdx == toIdx) return
        val mutable = tracks.toMutableList()
        val item = mutable.removeAt(fromIdx)
        mutable.add(toIdx, item)
        mutable.forEachIndexed { index, track ->
            dao.updateTrackPosition(playlistId, track.id, index)
        }
    }

    suspend fun importAudioUris(uris: List<Uri>, targetPlaylistId: Long?): Int =
        withContext(Dispatchers.IO) {
            var importedCount = 0
            for (uri in uris) {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: SecurityException) {
                    // Some providers don't support persistable permissions; still playable in-session
                }

                val uriStr = uri.toString()
                val existing = dao.getTrackByUri(uriStr)
                val trackId = if (existing != null) {
                    existing.id
                } else {
                    val metadata = extractAudioMetadata(uri)
                    val newId = dao.insertTrack(
                        TrackEntity(
                            title = metadata.first,
                            artist = metadata.second,
                            uriString = uriStr,
                            durationMs = metadata.third,
                            isBuiltIn = false
                        )
                    )
                    if (newId > 0L) newId else dao.getTrackByUri(uriStr)?.id ?: -1L
                }

                if (trackId > 0L) {
                    importedCount++
                    if (targetPlaylistId != null) {
                        addTrackToPlaylist(targetPlaylistId, trackId)
                    }
                }
            }
            importedCount
        }

    private fun extractAudioMetadata(uri: Uri): Triple<String, String, Long> {
        var displayName: String? = null
        try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        displayName = cursor.getString(idx)
                    }
                }
            }
        } catch (_: Exception) {
        }

        val retriever = MediaMetadataRetriever()
        var title: String? = null
        var artist: String? = null
        var duration = 0L
        try {
            retriever.setDataSource(context, uri)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        val cleanTitle = title?.takeIf { it.isNotBlank() }
            ?: displayName?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
            ?: "Pista de audio"
        val cleanArtist = artist?.takeIf { it.isNotBlank() } ?: "Archivo local"
        return Triple(cleanTitle, cleanArtist, duration)
    }

    suspend fun saveCustomEqPreset(name: String, bands: List<Float>, preampDb: Float) {
        val clean = name.trim().ifEmpty { "Preset Personalizado" }
        dao.insertEqPreset(
            EqPresetEntity(
                name = clean,
                band0Db = bands.getOrElse(0) { 0f },
                band1Db = bands.getOrElse(1) { 0f },
                band2Db = bands.getOrElse(2) { 0f },
                band3Db = bands.getOrElse(3) { 0f },
                band4Db = bands.getOrElse(4) { 0f },
                preampDb = preampDb,
                isBuiltIn = false
            )
        )
    }

    suspend fun deleteCustomEqPreset(presetId: Long) {
        dao.deleteCustomEqPreset(presetId)
    }

    private fun TrackEntity.toAudioTrackItem(): AudioTrackItem = AudioTrackItem(
        id = id,
        title = title,
        artist = artist,
        uriString = uriString,
        durationMs = durationMs,
        isBuiltIn = isBuiltIn
    )
}
