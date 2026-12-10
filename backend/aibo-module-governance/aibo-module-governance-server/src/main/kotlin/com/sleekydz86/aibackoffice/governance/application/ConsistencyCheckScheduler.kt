package com.sleekydz86.aibackoffice.governance.application

import com.sleekydz86.aibackoffice.governance.infrastructure.config.ConsistencyProperties
import com.sleekydz86.aibackoffice.governance.infrastructure.persistence.SchedulerLockStore
import java.time.Clock
import java.time.LocalDateTime
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
class ConsistencyCheckScheduler(
    private val checks: ConsistencyCheckService,
    private val locks: SchedulerLockStore,
    private val properties: ConsistencyProperties,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Scheduled(cron = "\${aibo.consistency.cron:0 30 6 * * *}", zone = "Asia/Seoul")
    fun daily() {
        if (!properties.enabled) return
        runOnce()
    }

    fun runOnce(): Boolean {
        val now = LocalDateTime.now(clock)
        val acquired = runCatching { locks.tryAcquire(LOCK_NAME, now, properties.lockLease) }
            .onFailure { log.warn("상태 점검 잠금을 얻지 못했습니다. 이유={}", it.message) }
            .getOrDefault(false)
        if (!acquired) {
            log.info("오늘 상태 점검은 이미 다른 서버가 맡았거나 끝냈습니다.")
            return false
        }
        return try {
            checks.check()
            locks.complete(LOCK_NAME, now.toLocalDate())
            true
        } catch (exception: RuntimeException) {
            runCatching { locks.release(LOCK_NAME) }
            log.warn("상태 점검에 실패했습니다. 잠금을 풀고 다음 예약 때 다시 합니다. 이유={}", exception.message)
            false
        }
    }

    companion object {
        const val LOCK_NAME = "governance-consistency-check"
    }
}
