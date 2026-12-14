package blbl.cat3399.feature.player.engine

import androidx.media3.common.PlaybackException
import blbl.cat3399.core.api.video.VideoMediaRequestProfile
import blbl.cat3399.feature.player.AudioBalanceLevel
import blbl.cat3399.feature.player.DashAudioKind
import blbl.cat3399.feature.player.DashTrackInfo
import blbl.cat3399.feature.player.Playable
import blbl.cat3399.feature.player.subtitleRefreshDelayMs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import tv.danmaku.ijk.media.player.IMediaPlayer

class IjkPlaybackPolicyTest {
    private val profile = VideoMediaRequestProfile.WEB
    private val track = DashTrackInfo("video/mp4", "avc1", 1000L, 1920, 1080, "60", null)
    private val dash = Playable.Dash(
        videoUrl = "video1",
        audioUrl = "audio1",
        videoUrlCandidates = listOf("video1", "video2", "video3"),
        audioUrlCandidates = listOf("audio1", "audio2"),
        videoMediaRequestProfile = profile,
        audioMediaRequestProfile = profile,
        videoTrackInfo = track,
        audioTrackInfo = track.copy(mimeType = "audio/mp4", codecs = "mp4a"),
        qn = 80,
        codecid = 7,
        audioId = 30280,
        audioKind = DashAudioKind.NORMAL,
        isDolbyVision = false,
    )

    @Test
    fun usesBundledIjkAndRespectsExplicitExoSelection() {
        val ijk = PlayerEngineKind.IjkPlayer
        val exo = PlayerEngineKind.ExoPlayer
        assertEquals(ijk, ijk.availableFor(AudioBalanceLevel.Off))
        assertEquals(exo, ijk.availableFor(AudioBalanceLevel.High))
        assertEquals(exo, exo.availableFor(AudioBalanceLevel.Off))
    }

    @Test
    fun switchesOnlyCompatibleVideoTrackAndKeepsAudio() {
        val target = Playable.DashVideoRepresentation(
            "720p", listOf("720p", "720p-backup"), profile, track.copy(height = 720), 64, 7, false,
        )
        val catalog = dash.copy(videoRepresentations = listOf(target.copy(codecid = 12), target))
        val selected = requireNotNull(catalog.withIjkQuality(64))
        assertEquals("720p", selected.videoUrl)
        assertEquals(target.videoUrlCandidates, selected.videoUrlCandidates)
        assertEquals(720, selected.videoTrackInfo.height)
        assertEquals(dash.audioTrackInfo, selected.audioTrackInfo)
        assertEquals(dash.audioId, selected.audioId)
        assertNull(catalog.withIjkQuality(120))
        assertNull(catalog.copy(audioMediaRequestProfile = VideoMediaRequestProfile.APP).withIjkQuality(64))
    }

    @Test
    fun exhaustsDashBackupsWithoutCycling() {
        val second = requireNotNull(dash.nextIjkCdn()) as Playable.Dash
        assertEquals("video2", second.videoUrl)
        assertEquals("audio2", second.audioUrl)
        val third = requireNotNull(second.nextIjkCdn()) as Playable.Dash
        assertEquals("video3", third.videoUrl)
        assertEquals("audio2", third.audioUrl)
        assertNull(third.nextIjkCdn())
    }

    @Test
    fun handlesProgressiveAndSilentStreamsWithDuplicateUrls() {
        val urls = listOf("primary", "", "primary", "secondary", "primary")
        val progressive = Playable.Progressive("primary", urls, profile)
        val silent = Playable.VideoOnly("primary", urls, profile, 80, 7, false)
        assertEquals(progressive.copy(url = "secondary"), progressive.nextIjkCdn())
        assertEquals(silent.copy(videoUrl = "secondary"), silent.nextIjkCdn())
        assertNull(progressive.nextIjkCdn()?.nextIjkCdn())
        assertNull(silent.nextIjkCdn()?.nextIjkCdn())
    }

    @Test
    fun distinguishesNetworkFailuresFromFormatErrors() {
        assertEquals(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT, ijkPlaybackErrorCode(1, IMediaPlayer.MEDIA_ERROR_TIMED_OUT))
        assertEquals(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, ijkPlaybackErrorCode(IMediaPlayer.MEDIA_ERROR_IO, 0))
        assertEquals(PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED, ijkPlaybackErrorCode(1, IMediaPlayer.MEDIA_ERROR_UNSUPPORTED))
        assertEquals(PlaybackException.ERROR_CODE_UNSPECIFIED, ijkPlaybackErrorCode(1, 0))
    }

    @Test
    fun schedulesSubtitleEventsAgainstPlaybackSpeedAndBoundsPolling() {
        assertEquals(100L, subtitleRefreshDelayMs(1_000_000, 1_200_000, 2f))
        assertEquals(200L, subtitleRefreshDelayMs(1_000_000, 1_100_000, 0.5f))
        assertEquals(16L, subtitleRefreshDelayMs(1_000_000, 1_000_001, 1f))
        assertEquals(250L, subtitleRefreshDelayMs(1_000_000, null, 1f))
    }
}
