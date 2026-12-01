package com.sleekydz86.aibackoffice.governance.infrastructure.persistence

import java.lang.management.ManagementFactory
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import org.springframework.stereotype.Component

@Component
class SchedulerLockStore(private val mapper: SchedulerLockMapper) {

    private val owner: String = ManagementFactory.getRuntimeMXBean().name.take(MAX_OWNER)

    fun tryAcquire(name: String, now: LocalDateTime, lease: Duration): Boolean {
        mapper.insertIfMissing(name)
        return mapper.acquire(name, now, now.toLocalDate(), now.plus(lease), owner) == 1
    }

    fun complete(name: String, today: LocalDate) {
        mapper.complete(name, today)
    }

    fun release(name: String) {
        mapper.release(name)
    }

    companion object {
        private const val MAX_OWNER = 100
    }
}
