package com.sleekydz86.aibackoffice.mcp.infrastructure.tool

import com.sleekydz86.aibackoffice.mcp.application.ChangeRecordStore
import com.sleekydz86.aibackoffice.mcp.application.ToolCatalog
import com.sleekydz86.aibackoffice.mcp.application.tool.McpToolHandler
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.DownstreamClients
import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock

class ToolCatalogContractTest {

    private val clients = mock<DownstreamClients>()

    private val handlers: List<McpToolHandler> = listOf(
        ContentSearchTitlesTool(clients),
        ContentGetTitleTool(clients),
        ContentFindByExternalIdTool(clients),
        ContentSearchTmdbCandidatesTool(clients),
        ContentLinkExternalIdTool(clients),
        ContentUpdateLocalizationTool(clients),
        ContentApplyTmdbTool(clients),
        ContentDraftLocalizationTool(clients),
        ContentGetQualityReportTool(clients),
        ContentGetMigrationStatusTool(clients),
        ContentFindMissingEpisodesTool(clients),
        ContentAddMissingEpisodesTool(clients),
        ContentCompareTmdbTool(clients),
        ContentGetCoStarsTool(clients),
        ContentGetPersonCreditsTool(clients),
        ContentFindDuplicateTitlesTool(clients),
        ScheduleListSlotsTool(clients),
        ScheduleFindConflictsTool(clients),
        ScheduleCreateDraftTool(clients),
        ScheduleCreateUrgentDraftTool(clients),
        SchedulePublishSlotTool(clients),
        ScheduleCancelSlotTool(clients),
        IssueSearchTool(clients),
        IssueGetTool(clients),
        IssueCreateTool(clients),
        IssueAssignTool(clients),
        IssueAddCommentTool(clients),
        IssueResolveTool(clients),
        ExposureHideContentTool(clients),
        ExposureRestoreContentTool(clients),
        ApprovalListPendingTool(clients),
        ApprovalGetTool(clients),
        AuditSearchTool(clients),
        AutomationListCandidatesTool(clients),
        RevertChangeTool(mock<ChangeRecordStore>(), emptyList()),
    )

    private fun seededPolicies(): Map<String, String> {
        val folder = Path.of("../../aibo-module-governance/aibo-module-governance-server/src/main/resources/db/migration")
        val seeds = listOf("V2__insert_tool_policies.sql", "V4__insert_revert_tool_policy.sql", "V7__insert_urgent_draft_tool_policy.sql", "V8__insert_episode_tool_policy.sql", "V9__insert_person_tool_policy.sql", "V10__insert_duplicate_title_tool_policy.sql", "V11__insert_content_draft_tool_policy.sql", "V12__update_localization_tool_approval.sql").map { Files.readString(folder.resolve(it)) }
        val row = Regex("""\('([a-z_]+)',\s*'([a-z]+)',\s*'([A-Z_]+)'""")
        val raised = Regex("""SET risk_level = '([A-Z_]+)'[^;]*WHERE tool_name = '([a-z_]+)'""")
        val inserted = seeds.flatMap { row.findAll(it).toList() }.associate { it.groupValues[1] to it.groupValues[3] }
        val updated = seeds.flatMap { raised.findAll(it).toList() }.associate { it.groupValues[2] to it.groupValues[1] }
        return inserted + updated
    }

    @Test
    @DisplayName("등록한 툴 35개 이름이 governance 툴 정책 기준 데이터와 똑같다")
    fun namesMatchPolicySeed() {
        // given
        val seeded = seededPolicies()

        // when
        val names = ToolCatalog(handlers).all().map { it.definition.name }.toSet()

        // then
        assertEquals(35, names.size)
        assertEquals(seeded.keys, names)
    }

    @Test
    @DisplayName("승인이 필요한 툴은 정확히 열 개이고 모두 승인 요청 이유를 받을 수 있다")
    fun approvalToolsAcceptReason() {
        // given
        val high = seededPolicies().filterValues { it == "WRITE_HIGH" }.keys

        // when
        val reasonless = handlers.filter { it.definition.name in high }.filterNot { handler ->
            @Suppress("UNCHECKED_CAST")
            val properties = handler.definition.inputSchema["properties"] as Map<String, Any?>
            "reason" in properties
        }

        // then
        assertEquals(setOf("content_link_external_id", "content_add_missing_episodes", "content_draft_localization", "content_update_localization", "schedule_create_urgent_draft", "schedule_publish_slot", "schedule_cancel_slot", "exposure_hide_content", "exposure_restore_content", "revert_change"), high)
        assertTrue(reasonless.isEmpty(), "이유 칸이 없는 승인 툴: ${reasonless.map { it.definition.name }}")
    }

    @Test
    @DisplayName("모든 툴은 설명과 객체 입력 형식을 가진다")
    fun everyToolDescribed() {
        // when
        val broken = handlers.filter { it.definition.description.isBlank() || it.definition.inputSchema["type"] != "object" }

        // then
        assertTrue(broken.isEmpty())
    }
}
