package io.stellair.readonly.internal

/** Wire paths, kept in one place so that signing and sending cannot drift apart. */
internal object Endpoints {
    internal const val LOGIN: String = "/api/ir/login"
    internal const val CHART_BOARD: String = "/api/chart/board"
    internal const val COURSE_BOARD: String = "/api/course/board"
    internal const val CHART_GHOST: String = "/api/chart/ghost"
    internal const val RIVALS: String = "/api/ir/rivals"
    internal const val RIVAL: String = "/api/ir/rival"
}
