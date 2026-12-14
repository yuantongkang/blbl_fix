package blbl.cat3399.core.tv

internal data class TvDisplayMode(val id: Int, val width: Int, val height: Int, val refreshRate: Float)

internal fun preferredTvMode(width: Int, height: Int, modes: List<TvDisplayMode>): TvDisplayMode? =
    modes.asSequence()
        .filter { it.width == width && it.height == height }
        .filter { it.refreshRate.isFinite() && it.refreshRate > 60f }
        .maxByOrNull { it.refreshRate }
