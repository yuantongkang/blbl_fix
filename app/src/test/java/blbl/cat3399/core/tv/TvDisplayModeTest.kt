package blbl.cat3399.core.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TvDisplayModeTest {
    @Test
    fun selectsHighestAdvertisedRefreshRateAtCurrentResolution() {
        val modes = listOf(
            TvDisplayMode(1, 3840, 2160, 60f),
            TvDisplayMode(2, 3840, 2160, 119.88f),
            TvDisplayMode(3, 1920, 1080, 144f),
            TvDisplayMode(4, 3840, 2160, 90f),
        )
        assertEquals(2, preferredTvMode(3840, 2160, modes)?.id)
        assertEquals(3, preferredTvMode(1920, 1080, modes)?.id)
    }

    @Test
    fun leavesRefreshRateToSystemWhenHighRefreshRequiresLowerResolution() {
        val modes = listOf(TvDisplayMode(1, 3840, 2160, 60f), TvDisplayMode(2, 1920, 1080, 120f))
        assertNull(preferredTvMode(3840, 2160, modes))
    }

    @Test
    fun ignoresMissingAndInvalidRates() {
        assertNull(preferredTvMode(1920, 1080, emptyList()))
        val modes = listOf(0f, Float.NaN, Float.POSITIVE_INFINITY, 59.94f).mapIndexed { index, rate ->
            TvDisplayMode(index + 1, 1920, 1080, rate)
        }
        assertNull(preferredTvMode(1920, 1080, modes))
    }
}
