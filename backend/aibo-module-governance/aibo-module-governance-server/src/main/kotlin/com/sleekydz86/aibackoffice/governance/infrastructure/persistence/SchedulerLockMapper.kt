package com.sleekydz86.aibackoffice.governance.infrastructure.persistence

import java.time.LocalDate
import java.time.LocalDateTime
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param

@Mapper
interface SchedulerLockMapper {

    fun insertIfMissing(@Param("name") name: String): Int

    fun acquire(
        @Param("name") name: String,
        @Param("now") now: LocalDateTime,
        @Param("today") today: LocalDate,
        @Param("lockedUntil") lockedUntil: LocalDateTime,
        @Param("owner") owner: String,
    ): Int

    fun complete(@Param("name") name: String, @Param("today") today: LocalDate): Int

    fun release(@Param("name") name: String): Int
}
