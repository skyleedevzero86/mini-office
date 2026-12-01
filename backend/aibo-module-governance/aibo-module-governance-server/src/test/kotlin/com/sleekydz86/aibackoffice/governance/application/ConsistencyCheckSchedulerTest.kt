package com.sleekydz86.aibackoffice.governance.application

import com.sleekydz86.aibackoffice.common.Zones
import com.sleekydz86.aibackoffice.governance.infrastructure.config.ConsistencyProperties
import com.sleekydz86.aibackoffice.governance.infrastructure.persistence.SchedulerLockStore
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class ConsistencyCheckSchedulerTest {

    private val now = LocalDateTime.of(2026, 12, 4, 6, 30)
    private val clock = Clock.fixed(now.atZone(Zones.SEOUL).toInstant(), Zones.SEOUL)
    private val checks = mock<ConsistencyCheckService>()
    private val locks = mock<SchedulerLockStore>()
    private val lease = Duration.ofMinutes(30)

    private fun scheduler(enabled: Boolean = true) = ConsistencyCheckScheduler(checks, locks, ConsistencyProperties(enabled, lease), clock)

    @Test
    @DisplayName("잠금을 얻으면 점검하고 오늘 날짜로 끝냈다고 남긴다")
    fun runsWhenLockAcquired() {
        // given
        whenever(locks.tryAcquire(ConsistencyCheckScheduler.LOCK_NAME, now, lease)).thenReturn(true)

        // when
        val ran = scheduler().runOnce()

        // then
        assertTrue(ran)
        verify(checks).check()
        verify(locks).complete(ConsistencyCheckScheduler.LOCK_NAME, now.toLocalDate())
    }

    @Test
    @DisplayName("다른 서버가 잠금을 가졌으면 점검하지 않는다")
    fun skipsWhenLockHeld() {
        // given
        whenever(locks.tryAcquire(ConsistencyCheckScheduler.LOCK_NAME, now, lease)).thenReturn(false)

        // when
        val ran = scheduler().runOnce()

        // then
        assertFalse(ran)
        verify(checks, never()).check()
    }

    @Test
    @DisplayName("점검이 실패하면 끝냈다고 남기지 않고 잠금만 푼다")
    fun releasesOnFailure() {
        // given
        whenever(locks.tryAcquire(ConsistencyCheckScheduler.LOCK_NAME, now, lease)).thenReturn(true)
        whenever(checks.check()).thenThrow(IllegalStateException("데이터베이스 오류"))

        // when
        val ran = scheduler().runOnce()

        // then
        assertFalse(ran)
        verify(locks).release(ConsistencyCheckScheduler.LOCK_NAME)
        verify(locks, never()).complete(any(), any())
    }

    @Test
    @DisplayName("설정으로 끄면 예약 시각이 되어도 잠금을 잡지 않는다")
    fun disabledDoesNothing() {
        // when
        scheduler(enabled = false).daily()

        // then
        verify(locks, never()).tryAcquire(any(), any(), any())
        verify(checks, never()).check()
    }
}
