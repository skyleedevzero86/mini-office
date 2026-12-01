package com.sleekydz86.aibackoffice.governance.support

import java.time.LocalDateTime
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param

@Mapper
interface GovernanceTestMapper {

    fun selectApprovalStatus(@Param("id") id: Long): String?

    fun selectApprovalExpiresAt(@Param("id") id: Long): LocalDateTime?

    fun updateApprovalExpiresAt(@Param("id") id: Long, @Param("expiresAt") expiresAt: LocalDateTime): Int

    fun countOutboxByAction(@Param("action") action: String, @Param("resourceId") resourceId: String): Long
}
