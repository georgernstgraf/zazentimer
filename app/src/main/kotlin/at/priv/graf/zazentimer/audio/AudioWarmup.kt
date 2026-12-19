package at.priv.graf.zazentimer.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

object AudioWarmup {
    private const val TAG = "ZMT_AudioWarmup"
    private const val SAMPLE_RATE_HZ = 44100
    private const val TARGET_BUFFER_DURATION_MS = 60
    private const val BYTES_PER_SAMPLE = 2
    private const val MILLIS_PER_SECOND = 1000
    private const val MS_PER_SECOND = 1000L
    internal const val TARGET_BUFFER_BYTES =
        SAMPLE_RATE_HZ * TARGET_BUFFER_DURATION_MS / MILLIS_PER_SECOND * BYTES_PER_SAMPLE
    private const val POLL_INTERVAL_MS = 10L
    private const val MIN_DEADLINE_MS = 250L
    private const val DEADLINE_BUFFER_FACTOR = 4L

    internal fun buildAudioAttributes(): AudioAttributes =
        AudioAttributes
            .Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

    internal fun buildAudioFormat(): AudioFormat =
        AudioFormat
            .Builder()
            .setSampleRate(SAMPLE_RATE_HZ)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .build()

    @Suppress("UNUSED_PARAMETER")
    suspend fun warmUp(context: Context) {
        warmUpInternal(
            minBufferSize = {
                AudioTrack.getMinBufferSize(
                    SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
            },
            trackFactory = { bufferSizeInBytes -> buildTrack(bufferSizeInBytes) },
            wait = { ms -> delay(ms) },
        )
    }

    internal fun buildTrack(bufferSizeInBytes: Int): AudioTrack =
        AudioTrack
            .Builder()
            .setAudioAttributes(buildAudioAttributes())
            .setAudioFormat(buildAudioFormat())
            .setBufferSizeInBytes(bufferSizeInBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

    @Suppress("ReturnCount")
    internal suspend fun warmUpInternal(
        minBufferSize: () -> Int,
        trackFactory: (Int) -> AudioTrack,
        wait: suspend (Long) -> Unit,
    ) {
        val minBytes = minBufferSizeOrNull(minBufferSize) ?: return
        val bufferSizeInBytes = maxOf(minBytes, TARGET_BUFFER_BYTES)
        val track = createTrackOrNull(trackFactory, bufferSizeInBytes) ?: return
        if (track.state != AudioTrack.STATE_INITIALIZED) {
            Log.w(TAG, "Warm-up skipped: track state=${track.state}")
            releaseQuietly(track)
            return
        }
        try {
            val bufferSizeInFrames =
                track.bufferSizeInFrames.takeIf { it > 0 } ?: (bufferSizeInBytes / BYTES_PER_SAMPLE)
            if (!writeFullSilenceBuffer(track, bufferSizeInFrames)) {
                return
            }
            track.play()
            val bufferDurationMs = bufferSizeInFrames * MS_PER_SECOND / SAMPLE_RATE_HZ
            val deadlineMs = maxOf(MIN_DEADLINE_MS, DEADLINE_BUFFER_FACTOR * bufferDurationMs)
            val played =
                withTimeoutOrNull(deadlineMs) {
                    while (track.playbackHeadPosition < bufferSizeInFrames) {
                        wait(POLL_INTERVAL_MS)
                    }
                    true
                } ?: false
            if (played) {
                Log.d(TAG, "Warm-up completed: frames=$bufferSizeInFrames durationMs=$bufferDurationMs")
            } else {
                Log.w(
                    TAG,
                    "Warm-up deadline expired: frames=$bufferSizeInFrames deadlineMs=$deadlineMs",
                )
            }
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Warm-up failed", e)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Warm-up failed with invalid argument", e)
        } finally {
            stopAndRelease(track)
        }
    }

    private fun minBufferSizeOrNull(minBufferSize: () -> Int): Int? =
        try {
            val minBytes = minBufferSize()
            if (minBytes < 0) {
                Log.w(TAG, "Warm-up skipped: getMinBufferSize returned $minBytes")
                null
            } else {
                minBytes
            }
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Warm-up skipped: getMinBufferSize failed", e)
            null
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Warm-up skipped: getMinBufferSize failed", e)
            null
        }

    private fun createTrackOrNull(
        trackFactory: (Int) -> AudioTrack,
        bufferSizeInBytes: Int,
    ): AudioTrack? =
        try {
            trackFactory(bufferSizeInBytes)
        } catch (e: UnsupportedOperationException) {
            Log.w(TAG, "Warm-up skipped: AudioTrack creation unsupported", e)
            null
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Warm-up skipped: AudioTrack creation failed", e)
            null
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Warm-up skipped: AudioTrack creation failed", e)
            null
        }

    private fun writeFullSilenceBuffer(
        track: AudioTrack,
        bufferSizeInFrames: Int,
    ): Boolean {
        val silence = ShortArray(bufferSizeInFrames)
        var framesWritten = 0
        while (framesWritten < bufferSizeInFrames) {
            val written =
                track.write(
                    silence,
                    framesWritten,
                    bufferSizeInFrames - framesWritten,
                    AudioTrack.WRITE_BLOCKING,
                )
            if (written <= 0) {
                Log.w(TAG, "Warm-up skipped: write returned $written")
                return false
            }
            framesWritten += written
        }
        return true
    }

    private fun stopAndRelease(track: AudioTrack) {
        try {
            track.stop()
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Warm-up stop failed", e)
        }
        releaseQuietly(track)
    }

    private fun releaseQuietly(track: AudioTrack) {
        try {
            track.release()
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Warm-up release failed", e)
        }
    }
}
