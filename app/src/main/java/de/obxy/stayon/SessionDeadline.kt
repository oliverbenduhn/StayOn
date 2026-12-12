package de.obxy.stayon

internal fun sessionDeadline(startedAt: Long, durationMinutes: Int): Long? =
    if (durationMinutes > 0) startedAt + durationMinutes * 60_000L else null
