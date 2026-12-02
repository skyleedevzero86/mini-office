package com.sleekydz86.aibackoffice.governance.integration

import com.sleekydz86.aibackoffice.governance.support.GovernanceIntegrationTestSupport
import com.sleekydz86.aibackoffice.governance.support.TestKey
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.dao.DataAccessException

@Tag("integration")
class AuditLogAppendOnlyIntegrationTest : GovernanceIntegrationTestSupport() {

    @Test
    @DisplayName("이미 남은 감사 기록은 데이터베이스가 고치기와 지우기를 모두 막는다")
    fun auditLogsAreAppendOnly() {
        // given
        val key = TestKey()
        db.insertAuditLog(key)
        val id = key.id!!

        // when
        val update = assertThrows<DataAccessException> { db.updateAuditLogReason(id) }
        val delete = assertThrows<DataAccessException> { db.deleteAuditLog(id) }

        // then
        assertTrue(update.mostSpecificCause.message!!.contains("고칠 수 없습니다"))
        assertTrue(delete.mostSpecificCause.message!!.contains("지울 수 없습니다"))
        assertEquals(1L, db.countAuditLog(id))
    }
}
