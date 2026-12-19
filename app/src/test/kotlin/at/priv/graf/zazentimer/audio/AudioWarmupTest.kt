package at.priv.graf.zazentimer.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class AudioWarmupTest {
    private val track = mockk<AudioTrack>()

    @Test
    fun targetBufferBytes_is60msAt44100HzMonoPcm16() {
        assertThat(AudioWarmup.TARGET_BUFFER_BYTES).isEqualTo(5292)
    }

    @Test
    fun buildAudioAttributes_usesAlarmSonification() {
        val attrs = AudioWarmup.buildAudioAttributes()
        assertThat(attrs.usage).isEqualTo(AudioAttributes.USAGE_ALARM)
        assertThat(attrs.contentType).isEqualTo(AudioAttributes.CONTENT_TYPE_SONIFICATION)
    }

    @Test
    fun buildAudioFormat_isMonoPcm16At44100() {
        val format = AudioWarmup.buildAudioFormat()
        assertThat(format.sampleRate).isEqualTo(44100)
        assertThat(format.channelMask).isEqualTo(AudioFormat.CHANNEL_OUT_MONO)
        assertThat(format.encoding).isEqualTo(AudioFormat.ENCODING_PCM_16BIT)
    }

    @Test
    fun warmUpInternal_playsFullBufferAndReleasesAfterPositionReached() =
        runTest {
            val events = mutableListOf<String>()
            var position = 0
            val bufferBytes = 5292
            val frames = bufferBytes / 2
            every { track.state } returns AudioTrack.STATE_INITIALIZED
            every { track.bufferSizeInFrames } returns frames
            every { track.write(any<ShortArray>(), any(), any(), any()) } answers {
                val size = arg<Int>(2)
                events += "write:$size"
                size
            }
            every { track.play() } answers { events += "play" }
            every { track.playbackHeadPosition } answers { position }
            every { track.stop() } answers { events += "stop" }
            every { track.release() } answers { events += "release" }

            var requestedBytes = -1
            AudioWarmup.warmUpInternal(
                minBufferSize = { bufferBytes },
                trackFactory = {
                    requestedBytes = it
                    track
                },
                wait = {
                    events += "wait"
                    position = frames
                },
            )

            assertThat(requestedBytes).isEqualTo(bufferBytes)
            assertThat(events)
                .containsExactly("write:$frames", "play", "wait", "stop", "release")
                .inOrder()
        }

    @Test
    fun warmUpInternal_usesTargetBufferWhenMinBufferIsSmaller() =
        runTest {
            val frames = 2646
            var position = 0
            every { track.state } returns AudioTrack.STATE_INITIALIZED
            every { track.bufferSizeInFrames } returns frames
            every { track.write(any<ShortArray>(), any(), any(), any()) } answers { arg<Int>(2) }
            every { track.play() } just runs
            every { track.playbackHeadPosition } answers { position }
            every { track.stop() } just runs
            every { track.release() } just runs

            var requestedBytes = -1
            AudioWarmup.warmUpInternal(
                minBufferSize = { 100 },
                trackFactory = {
                    requestedBytes = it
                    track
                },
                wait = { position = frames },
            )

            assertThat(requestedBytes).isEqualTo(AudioWarmup.TARGET_BUFFER_BYTES)
            verify(exactly = 1) { track.write(any<ShortArray>(), any(), 2646, any()) }
        }

    @Test
    fun warmUpInternal_respectsLargerMinBufferAndDerivesDeadlineFromBuffer() =
        runTest {
            val frames = 44100
            every { track.state } returns AudioTrack.STATE_INITIALIZED
            every { track.bufferSizeInFrames } returns frames
            every { track.write(any<ShortArray>(), any(), any(), any()) } answers { arg<Int>(2) }
            every { track.play() } just runs
            every { track.playbackHeadPosition } returns 0
            every { track.stop() } just runs
            every { track.release() } just runs

            var requestedBytes = -1
            AudioWarmup.warmUpInternal(
                minBufferSize = { 88200 },
                trackFactory = {
                    requestedBytes = it
                    track
                },
                wait = { delay(it) },
            )

            assertThat(requestedBytes).isEqualTo(88200)
            verify(exactly = 1) { track.write(any<ShortArray>(), any(), frames, any()) }
            verify(exactly = 1) { track.stop() }
            verify(exactly = 1) { track.release() }
            assertThat(testScheduler.currentTime).isAtLeast(4000L)
        }

    @Test
    fun warmUpInternal_deadlineExpiry_stopsAndReleases() =
        runTest {
            val frames = 2646
            every { track.state } returns AudioTrack.STATE_INITIALIZED
            every { track.bufferSizeInFrames } returns frames
            every { track.write(any<ShortArray>(), any(), any(), any()) } returns frames
            every { track.play() } just runs
            every { track.playbackHeadPosition } returns 0
            every { track.stop() } just runs
            every { track.release() } just runs

            AudioWarmup.warmUpInternal(
                minBufferSize = { 5292 },
                trackFactory = { track },
                wait = { delay(it) },
            )

            verify(exactly = 1) { track.play() }
            verify(exactly = 1) { track.stop() }
            verify(exactly = 1) { track.release() }
            assertThat(testScheduler.currentTime).isAtLeast(250L)
        }

    @Test
    fun warmUpInternal_writeError_skipsPlaybackAndReleases() =
        runTest {
            val frames = 2646
            every { track.state } returns AudioTrack.STATE_INITIALIZED
            every { track.bufferSizeInFrames } returns frames
            every { track.write(any<ShortArray>(), any(), any(), any()) } returns -1
            every { track.stop() } just runs
            every { track.release() } just runs

            AudioWarmup.warmUpInternal(
                minBufferSize = { 5292 },
                trackFactory = { track },
                wait = {},
            )

            verify(exactly = 0) { track.play() }
            verify(exactly = 1) { track.stop() }
            verify(exactly = 1) { track.release() }
        }

    @Test
    fun warmUpInternal_playThrows_stillReleases() =
        runTest {
            val frames = 2646
            every { track.state } returns AudioTrack.STATE_INITIALIZED
            every { track.bufferSizeInFrames } returns frames
            every { track.write(any<ShortArray>(), any(), any(), any()) } returns frames
            every { track.play() } throws IllegalStateException("boom")
            every { track.stop() } just runs
            every { track.release() } just runs

            AudioWarmup.warmUpInternal(
                minBufferSize = { 5292 },
                trackFactory = { track },
                wait = {},
            )

            verify(exactly = 1) { track.stop() }
            verify(exactly = 1) { track.release() }
        }

    @Test
    fun warmUpInternal_trackNotInitialized_skipsAndReleases() =
        runTest {
            every { track.state } returns AudioTrack.STATE_UNINITIALIZED
            every { track.release() } just runs

            AudioWarmup.warmUpInternal(
                minBufferSize = { 5292 },
                trackFactory = { track },
                wait = {},
            )

            verify(exactly = 0) { track.write(any<ShortArray>(), any(), any(), any()) }
            verify(exactly = 0) { track.play() }
            verify(exactly = 1) { track.release() }
        }

    @Test
    fun warmUpInternal_trackCreationUnsupported_skipsWithoutCrash() =
        runTest {
            AudioWarmup.warmUpInternal(
                minBufferSize = { 5292 },
                trackFactory = { throw UnsupportedOperationException("no AudioTrack") },
                wait = {},
            )
        }

    @Test
    fun warmUpInternal_negativeMinBufferSize_skipsWithoutTrackCreation() =
        runTest {
            var factoryCalled = false
            AudioWarmup.warmUpInternal(
                minBufferSize = { -1 },
                trackFactory = {
                    factoryCalled = true
                    track
                },
                wait = {},
            )

            assertThat(factoryCalled).isFalse()
        }
}
