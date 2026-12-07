package com.englishmaster.academy.core.common

import java.time.LocalDate
import java.time.ZoneId

/** Abstraction over wall-clock time so streaks, SRS scheduling and planners are deterministic in tests. */
interface ClockProvider {
    fun nowMillis(): Long
    fun zoneId(): ZoneId
    fun today(): LocalDate = LocalDate.ofInstant(java.time.Instant.ofEpochMilli(nowMillis()), zoneId())
    fun currentEpochDay(): Long = today().toEpochDay()
}

class SystemClockProvider(
    private val zone: ZoneId = ZoneId.systemDefault()
) : ClockProvider {
    override fun nowMillis(): Long = System.currentTimeMillis()
    override fun zoneId(): ZoneId = zone
}

class FixedClockProvider(
    var currentMillis: Long,
    private val zone: ZoneId = ZoneId.of("UTC")
) : ClockProvider {
    override fun nowMillis(): Long = currentMillis
    override fun zoneId(): ZoneId = zone
}
