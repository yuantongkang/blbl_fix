package blbl.cat3399.feature.player.engine

import androidx.media3.common.PlaybackException
import blbl.cat3399.feature.player.Playable
import tv.danmaku.ijk.media.player.IMediaPlayer

internal fun ijkPlaybackErrorCode(what: Int, extra: Int): Int {
    for (code in listOf(extra, what)) {
        when (code) {
            IMediaPlayer.MEDIA_ERROR_IO -> return PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
            IMediaPlayer.MEDIA_ERROR_TIMED_OUT -> return PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
            IMediaPlayer.MEDIA_ERROR_MALFORMED -> return PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED
            IMediaPlayer.MEDIA_ERROR_UNSUPPORTED -> return PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED
            IMediaPlayer.MEDIA_ERROR_NOT_VALID_FOR_PROGRESSIVE_PLAYBACK -> return PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED
        }
    }
    return PlaybackException.ERROR_CODE_UNSPECIFIED
}

internal fun PlaybackException.isIjkNetworkError(): Boolean =
    errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
        errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT

internal fun Playable.Dash.withIjkQuality(qn: Int): Playable.Dash? {
    val target = videoRepresentations.firstOrNull {
        it.qn == qn && it.codecid == codecid && it.videoMediaRequestProfile == audioMediaRequestProfile
    } ?: return null
    return copy(
        videoUrl = target.videoUrl,
        videoUrlCandidates = target.videoUrlCandidates,
        videoMediaRequestProfile = target.videoMediaRequestProfile,
        videoTrackInfo = target.videoTrackInfo,
        qn = target.qn,
        isDolbyVision = target.isDolbyVision,
    )
}

private fun List<String>.nextAfter(current: String): String? {
    val urls = filter(String::isNotBlank).distinct()
    return urls.getOrNull(urls.indexOf(current) + 1)
}

internal fun Playable.nextIjkCdn(): Playable? = when (this) {
    is Playable.Progressive -> urlCandidates.nextAfter(url)?.let { copy(url = it) }
    is Playable.VideoOnly -> videoUrlCandidates.nextAfter(videoUrl)?.let { copy(videoUrl = it) }
    is Playable.Dash -> {
        val video = videoUrlCandidates.nextAfter(videoUrl)
        val audio = audioUrlCandidates.nextAfter(audioUrl)
        if (video == null && audio == null) null else copy(videoUrl = video ?: videoUrl, audioUrl = audio ?: audioUrl)
    }
}
