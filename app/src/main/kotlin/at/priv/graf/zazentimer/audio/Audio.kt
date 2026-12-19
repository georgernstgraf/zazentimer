package at.priv.graf.zazentimer.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class Audio(
    private val context: Context,
    private val warmUp: suspend (Context) -> Unit = AudioWarmup::warmUp,
) : MediaPlayer.OnCompletionListener {
    @Volatile
    private var playing: Boolean = false

    @Volatile
    private var player: MediaPlayer? = null
    private val manager: AudioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    init {
        Log.d(TAG, "New Audio Instance")
    }

    suspend fun release() {
        Log.d(TAG, "Releasing Audio Instance")
        withContext(Dispatchers.IO) {
            stopAndRelease()
        }
    }

    private fun preparePlayer(
        uri: Uri,
        volume: Int,
    ): MediaPlayer {
        Log.d(TAG, "preparing Audio Player")
        return configurePlayer(MediaPlayer(), uri, volume)
    }

    private fun reuseExistingPlayer(
        player: MediaPlayer,
        uri: Uri,
        volume: Int,
    ): MediaPlayer {
        Log.d(TAG, "Reusing existing Audio Player")
        player.reset()
        return configurePlayer(player, uri, volume)
    }

    private fun configurePlayer(
        player: MediaPlayer,
        uri: Uri,
        volume: Int,
    ): MediaPlayer {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            player.setAudioAttributes(
                AudioAttributes
                    .Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
        } else {
            @Suppress("DEPRECATION")
            player.setAudioStreamType(AudioManager.STREAM_ALARM)
        }
        player.setDataSource(this.context, uri)
        player.prepare()
        val f = volume / VOLUME_SCALE
        player.setVolume(f, f)
        return player
    }

    private fun applyNormalPlaybackRate(player: MediaPlayer) {
        try {
            player.playbackParams =
                PlaybackParams()
                    .setSpeed(NORMAL_PLAYBACK_RATE)
                    .setPitch(NORMAL_PLAYBACK_RATE)
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Cannot set playback params", e)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Playback params not supported", e)
        } catch (e: UnsupportedOperationException) {
            Log.w(TAG, "Playback params unsupported", e)
        }
    }

    private fun stopAndRelease() {
        Log.d(TAG, "stopAndRelease Audio Instance")
        this.player?.let { p ->
            try {
                p.stop()
                p.reset()
            } catch (e: IllegalStateException) {
                Log.d(TAG, e.message ?: "")
            }
            try {
                p.release()
            } catch (e: IllegalStateException) {
                Log.d(TAG, e.message ?: "")
            }
            this.player = null
        }
    }

    suspend fun playAbsVolume(
        uri: Uri?,
        volume: Int,
    ) {
        if (uri == null) {
            Log.e(TAG, "Cannot play null URI")
            return
        }
        withContext(Dispatchers.IO) {
            val p = this@Audio.player
            this@Audio.player =
                if (p != null) {
                    reuseExistingPlayer(p, uri, volume)
                } else {
                    warmUp(this@Audio.context)
                    ensureActive()
                    preparePlayer(uri, volume)
                }
        }
        val p = this.player ?: return
        this.playing = true
        Log.d(TAG, "Start playing Bell")
        p.isLooping = false
        p.start()
        applyNormalPlaybackRate(p)
        p.setOnCompletionListener(this)
    }

    fun isPlaying(): Boolean = this.playing

    fun getStreamVolume(): Int {
        val streamMaxVolume = this.manager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        val streamVolume = this.manager.getStreamVolume(AudioManager.STREAM_ALARM).toFloat()
        val round = Math.round((VOLUME_SCALE * streamVolume) / streamMaxVolume)
        Log.d(TAG, "getStreamVolume: vol=$streamVolume max=$streamMaxVolume = $round")
        return round
    }

    override fun onCompletion(mediaPlayer: MediaPlayer) {
        Log.d(TAG, "onCompletion called")
        this.playing = false
        stopAndRelease()
    }

    companion object {
        private const val TAG = "ZMT_Audio"

        private const val VOLUME_SCALE = 100.0f
        private const val NORMAL_PLAYBACK_RATE = 1.0f
    }
}
