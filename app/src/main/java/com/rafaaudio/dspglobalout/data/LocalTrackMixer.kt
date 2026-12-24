package com.rafaaudio.dspglobalout.data

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.audiofx.DynamicsProcessing
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class MixerTrack internal constructor(
    val id: Long,
    val title: String,
    internal val player: MediaPlayer
) {
    var isPrepared by mutableStateOf(false)
    var isPlaying by mutableStateOf(false)
    var isMuted by mutableStateOf(false)
    var isSolo by mutableStateOf(false)
    var gainDb by mutableStateOf(-6f)
    var pan by mutableStateOf(0f)
    var durationMs by mutableIntStateOf(0)
    var positionMs by mutableIntStateOf(0)
    var errorMessage by mutableStateOf<String?>(null)
    var dynamicsErrorMessage by mutableStateOf<String?>(null)
    internal var dynamicsEffect: DynamicsProcessing? = null
    internal var dynamicsUnavailable = false
    internal var isReleased = false
}

class LocalTrackMixer(context: Context) {
    private val appContext = context.applicationContext
    val tracks = mutableStateListOf<MixerTrack>()
    var errorMessage by mutableStateOf<String?>(null)
        private set
    private var masterGainDb by mutableStateOf(0f)
    private var masterBalance by mutableStateOf(0f)
    private var masterMuted by mutableStateOf(false)
    private var dynamicsParams = DynamicsParams()
    private var nextId = 0L

    fun addTrack(uri: Uri) {
        val title = try {
            getDisplayName(uri)
        } catch (_: SecurityException) {
            errorMessage = "Nama file tidak dapat dibaca; audio tetap dapat dicoba."
            "Audio track"
        } catch (_: IllegalArgumentException) {
            "Audio track"
        }
        val player = MediaPlayer()
        val track = MixerTrack(++nextId, title, player)
        tracks.add(track)

        try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            player.setDataSource(appContext, uri)
            player.setOnPreparedListener { preparedPlayer ->
                if (!track.isReleased) {
                    track.durationMs = preparedPlayer.duration.coerceAtLeast(0)
                    track.isPrepared = true
                    applyMix()
                    applyDynamics(track)
                }
            }
            player.setOnCompletionListener {
                if (!track.isReleased) {
                    track.isPlaying = false
                    track.positionMs = 0
                }
            }
            player.setOnErrorListener { _, what, extra ->
                if (!track.isReleased) {
                    failTrack(track, "Audio tidak dapat diputar (error $what/$extra).")
                }
                true
            }
            player.prepareAsync()
        } catch (error: IllegalArgumentException) {
            failTrack(track, "Format atau file audio tidak didukung: ${error.message.orEmpty()}")
        } catch (error: java.io.IOException) {
            failTrack(track, "File audio tidak dapat dibuka: ${error.message.orEmpty()}")
        } catch (error: SecurityException) {
            failTrack(track, "Izin baca file audio ditolak: ${error.message.orEmpty()}")
        } catch (error: IllegalStateException) {
            failTrack(track, "Pemutar audio gagal disiapkan: ${error.message.orEmpty()}")
        }
    }

    fun playOrPause(track: MixerTrack) {
        if (!track.isPrepared || track.isReleased) return
        if (track.isPlaying) {
            track.player.pause()
            track.isPlaying = false
        } else {
            track.player.start()
            track.isPlaying = true
        }
    }

    fun seek(track: MixerTrack, positionMs: Int) {
        if (track.isPrepared && !track.isReleased) {
            val position = positionMs.coerceIn(0, track.durationMs)
            track.player.seekTo(position)
            track.positionMs = position
        }
    }

    fun refreshPosition(track: MixerTrack) {
        if (track.isPrepared && track.isPlaying && !track.isReleased) {
            track.positionMs = track.player.currentPosition.coerceIn(0, track.durationMs)
        }
    }

    fun setTrackGain(track: MixerTrack, gainDb: Float) {
        track.gainDb = gainDb.coerceIn(-60f, 0f)
        applyMix()
    }

    fun setDynamics(params: DynamicsParams) {
        dynamicsParams = params
        tracks.forEach(::applyDynamics)
    }

    fun setTrackPan(track: MixerTrack, pan: Float) {
        track.pan = pan.coerceIn(-1f, 1f)
        applyMix()
    }

    fun toggleMute(track: MixerTrack) {
        track.isMuted = !track.isMuted
        applyMix()
    }

    fun toggleSolo(track: MixerTrack) {
        track.isSolo = !track.isSolo
        applyMix()
    }

    fun setMaster(gainDb: Float, balance: Float, muted: Boolean) {
        masterGainDb = gainDb.coerceIn(-24f, 0f)
        masterBalance = balance.coerceIn(-1f, 1f)
        masterMuted = muted
        applyMix()
    }

    fun removeTrack(track: MixerTrack) {
        releaseTrack(track)
        tracks.remove(track)
    }

    fun clearError() {
        errorMessage = null
    }

    fun releaseAll() {
        tracks.toList().forEach(::releaseTrack)
        tracks.clear()
    }

    private fun applyMix() {
        val hasSolo = tracks.any { it.isSolo }
        tracks.forEach { track ->
            if (!track.isPrepared || track.isReleased) return@forEach
            val gains = calculateStereoGains(
                trackGainDb = track.gainDb,
                trackPan = track.pan,
                masterGainDb = masterGainDb,
                masterBalance = masterBalance,
                muted = masterMuted || track.isMuted || (hasSolo && !track.isSolo)
            )
            track.player.setVolume(gains.left, gains.right)
        }
    }

    private fun applyDynamics(track: MixerTrack) {
        if (!track.isPrepared || track.isReleased) return
        if (track.dynamicsUnavailable) return
        if (!dynamicsParams.isEnabled && track.dynamicsEffect == null) return

        var effect = track.dynamicsEffect
        try {
            val bands = dynamicsParams.bands.sortedBy { it.id }
            require(bands.size == 4) { "Dynamic EQ requires exactly four bands." }
            val activeEffect = effect ?: DynamicsProcessing(
                0,
                track.player.audioSessionId,
                buildDynamicsConfig(dynamicsParams)
            ).also {
                effect = it
                track.dynamicsEffect = it
            }
            if (!activeEffect.hasControl()) {
                throw UnsupportedOperationException("Device effect control is unavailable.")
            }

            bands.forEachIndexed { bandIndex, band ->
                for (channel in 0 until activeEffect.channelCount) {
                    val nativeBand = DynamicsProcessing.MbcBand(
                        activeEffect.getMbcBandByChannelIndex(channel, bandIndex)
                    )
                    nativeBand.setEnabled(band.isEnabled)
                    nativeBand.setCutoffFrequency(band.cutoffFrequencyHz)
                    nativeBand.setThreshold(band.thresholdDb)
                    nativeBand.setRatio(band.ratio)
                    nativeBand.setAttackTime(band.attackMs)
                    nativeBand.setReleaseTime(band.releaseMs)
                    nativeBand.setKneeWidth(band.kneeDb)
                    nativeBand.setPreGain(band.preGainDb)
                    nativeBand.setPostGain(band.postGainDb)
                    activeEffect.setMbcBandByChannelIndex(channel, bandIndex, nativeBand)
                }
            }
            activeEffect.enabled = dynamicsParams.isEnabled
            track.dynamicsErrorMessage = null
        } catch (error: IllegalArgumentException) {
            setDynamicsError(track, effect, error)
        } catch (error: IllegalStateException) {
            setDynamicsError(track, effect, error)
        } catch (error: UnsupportedOperationException) {
            setDynamicsError(track, effect, error)
        } catch (error: SecurityException) {
            setDynamicsError(track, effect, error)
        }
    }

    private fun buildDynamicsConfig(params: DynamicsParams): DynamicsProcessing.Config {
        val bands = params.bands.sortedBy { it.id }
        require(bands.size == 4) { "Dynamic EQ requires exactly four bands." }
        val mbc = DynamicsProcessing.Mbc(true, true, bands.size)
        bands.forEachIndexed { index, band ->
            mbc.setBand(
                index,
                DynamicsProcessing.MbcBand(
                    band.isEnabled,
                    band.cutoffFrequencyHz,
                    band.attackMs,
                    band.releaseMs,
                    band.ratio,
                    band.thresholdDb,
                    band.kneeDb,
                    -80f,
                    1f,
                    band.preGainDb,
                    band.postGainDb
                )
            )
        }
        return DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            2,
            false,
            0,
            true,
            bands.size,
            false,
            0,
            false
        )
            .setMbcAllChannelsTo(mbc)
            .setPreferredFrameDuration(10f)
            .build()
    }

    private fun setDynamicsError(
        track: MixerTrack,
        effect: DynamicsProcessing?,
        error: RuntimeException
    ) {
        effect?.release()
        track.dynamicsEffect = null
        track.dynamicsUnavailable = true
        track.dynamicsErrorMessage =
            "Dynamic EQ tidak tersedia: ${error.message ?: "efek perangkat gagal"}. Track diputar tanpa efek."
    }

    private fun failTrack(track: MixerTrack, message: String) {
        track.errorMessage = message
        track.isPrepared = false
        track.isPlaying = false
        track.isReleased = true
        track.dynamicsEffect?.release()
        track.dynamicsEffect = null
        track.player.release()
    }

    private fun releaseTrack(track: MixerTrack) {
        if (!track.isReleased) {
            if (track.isPrepared && track.isPlaying) track.player.pause()
            track.isReleased = true
            track.dynamicsEffect?.release()
            track.dynamicsEffect = null
            track.player.release()
        }
    }

    private fun getDisplayName(uri: Uri): String {
        val cursor = appContext.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )
        cursor?.use {
            if (it.moveToFirst()) {
                val nameIndex = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0) it.getString(nameIndex)?.let { name -> return name }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Audio track"
    }
}
