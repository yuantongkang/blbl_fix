@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package blbl.cat3399.feature.player

import androidx.media3.common.Player
import androidx.media3.extractor.text.Subtitle
import androidx.media3.extractor.text.webvtt.WebvttParser
import androidx.media3.ui.SubtitleView
import blbl.cat3399.core.log.AppLog
import blbl.cat3399.feature.player.engine.BlblPlayerEngine
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class IjkSubtitleRenderer(
    private val scope: CoroutineScope,
    private val engine: BlblPlayerEngine,
    private val view: SubtitleView,
) {
    private var trackPath: String? = null
    private var subtitle: Subtitle? = null
    private var loadJob: Job? = null
    private var renderJob: Job? = null

    fun setTrack(path: String?) {
        if (trackPath == path) return
        loadJob?.cancel()
        trackPath = path
        subtitle = null
        sync()
        if (path == null) return
        loadJob = scope.launch {
            try {
                subtitle = withContext(Dispatchers.IO) {
                    val data = File(path).readBytes()
                    WebvttParser().parseToLegacySubtitle(data, 0, data.size)
                }
                sync()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                trackPath = null
                AppLog.w("IjkPlayer", "字幕解析失败", failure)
            }
        }
    }

    fun sync() {
        renderJob?.cancel()
        val track = subtitle
        if (track == null || engine.playbackState == Player.STATE_IDLE || engine.playbackState == Player.STATE_ENDED) {
            view.setCues(emptyList())
            return
        }
        renderJob = scope.launch {
            var previousEvent: Int? = null
            while (isActive) {
                val positionUs = engine.currentPosition * 1000L
                val nextEvent = track.getNextEventTimeIndex(positionUs)
                if (previousEvent != nextEvent) {
                    view.setCues(track.getCues(positionUs))
                    previousEvent = nextEvent
                }
                if (!engine.isPlaying) break
                val nextUs = if (nextEvent < 0) null else track.getEventTime(nextEvent)
                delay(subtitleRefreshDelayMs(positionUs, nextUs, engine.playbackSpeed))
            }
        }
    }
}

internal fun subtitleRefreshDelayMs(positionUs: Long, nextUs: Long?, speed: Float): Long {
    if (nextUs == null) return 250L
    return ((nextUs - positionUs) / 1000.0 / speed).toLong().coerceIn(16L, 250L)
}
